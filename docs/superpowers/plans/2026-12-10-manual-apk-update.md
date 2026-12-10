# Manual APK Update via GitHub Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a manual-only "Vérifier les mises à jour" check in Settings that reads `update.json` from the public GitHub repo, proposes a download when `versionCode` is newer, downloads the APK with progress + SHA-256 check, and launches the Android installer.

**Architecture:** Keep the existing stack (Retrofit/Moshi/OkHttp, `SettingsDialog`, SharedPreferences era patterns). A new Moshi DTO + Retrofit service fetch `update.json`; a pure checker decides availability and maps errors to French messages; an OkHttp streaming downloader writes to `cacheDir/updates/update.apk`; intent helpers handle the Android 8+ unknown-sources permission; `SettingsDialog` wires everything with local `remember` state and one coroutine scope. No new dependency, no ViewModel, no navigation, no background check.

**Tech Stack:** Kotlin 2.2.10, Jetpack Compose Material 3, Retrofit 2.12.0, OkHttp 4.10.0, Moshi 1.15.2 (codegen), Coroutines, JUnit 4 + Robolectric (existing test deps only).

**Spec:** `docs/superpowers/specs/2026-12-10-manual-apk-update-design.md`

## Global Constraints

- Verification is **exclusively manual**: no check at app launch, no periodic/background check, no badge anywhere.
- Availability rule is exactly `remote.versionCode > BuildConfig.VERSION_CODE` (integers only, never version-name strings). Current installed version: `versionCode = 16`, `versionName = "4.8"`. **Target release for this feature (user ruling): `versionCode = 17`, `versionName = "5.0"` — bump applied in Task 6.**
- Remote file URL is exactly `https://raw.githubusercontent.com/cannes94/Courses-Sync/main/update.json`; the APK itself lives as a GitHub Release asset whose URL is in `apkUrl`.
- `applicationId` stays `com.aistudio.courses.xgdfza` (do not touch); FileProvider authority stays `${applicationId}.provider`.
- **No new Gradle dependency** in any task.
- Every future release APK must be signed with the **same release keystore** (env `KEYSTORE_PATH`/`STORE_PASSWORD`/`KEY_PASSWORD`) and a strictly higher `versionCode`, or Android refuses the update.
- Download destination is exactly `cacheDir/updates/update.apk`; install intent type is exactly `application/vnd.android.package-archive`.
- User-facing copy is French; exact strings are pinned in the task steps that introduce them.
- No forced update, no "ignore this version" persistence, no Play Store flow in this iteration.
- Commits stage only the files listed in that task — the working tree has pre-existing unrelated modifications (`app/build.gradle.kts`, `gradle/libs.versions.toml`) that must not be swept in.

## Review Focus

- `update.json` with `versionCode` equal or lower than installed (stale/rollback file) → never propose, show "Vous êtes à jour". Pinned by Task 1 tests.
- Offline, DNS failure, or 404 on the raw URL (file moved/renamed) → friendly French error in Settings, dialog stays open, buttons re-enabled. Pinned by Task 1 `friendlyMessage` tests + Task 5 `finally` reset.
- Truncated download or SHA-256 mismatch → downloaded file deleted, error shown, installer never launched. Pinned by Task 3 `matchesSha256` tests + downloader guards.
- Android 8+ device without "install unknown apps" granted → open `ACTION_MANAGE_UNKNOWN_APP_SOURCES` first; if the user still refuses, show the refusal message and launch no install intent. Pinned by Task 4 intent tests + Task 5 launcher branch.
- `apkUrl` empty/invalid or malformed `update.json` despite a higher `versionCode` → HTTP/parse failure surfaces as a message, never a crash and never a half-installed state. Pinned by Task 1 parsing test + Task 3 HTTP guard + Task 5 catch-all.

## File Structure

- Create `app/src/main/java/com/example/network/AppUpdateInfo.kt` — Moshi DTO for `update.json`.
- Create `app/src/main/java/com/example/network/AppUpdateService.kt` — Retrofit service for the raw file.
- Create `app/src/main/java/com/example/utils/AppUpdateChecker.kt` — pure availability rule + friendly error mapping (unit-testable on JVM).
- Create `app/src/main/java/com/example/network/AppApkDownloader.kt` — streaming download to cache + SHA-256 helpers.
- Create `app/src/main/java/com/example/utils/ApkInstaller.kt` — permission check + install/manage-sources intents.
- Modify `app/src/main/java/com/example/network/NetworkModule.kt` — `appUpdateService` (3rd Retrofit) + `downloadClient` (no logging interceptor, so APK bytes never hit Logcat).
- Modify `app/src/main/java/com/example/ui/components/SettingsDialog.kt` — "Mise à jour de l'application" section wired to the pieces above.
- Modify `app/src/main/AndroidManifest.xml` — add `REQUEST_INSTALL_PACKAGES`.
- Modify `app/src/main/res/xml/file_paths.xml` — add `<cache-path>` for `updates/`.
- Create `update.json` (repo root) — initial no-op state matching the shipped 5.0/code 17 (see Task 6 ruling).
- Modify `app/build.gradle.kts` (in Task 6) — bump to versionCode 17 / versionName "5.0".
- Create `docs/mises-a-jour.md` — release procedure (keystore, GitHub Release, SHA-256, JSON update order).
- Tests: `app/src/test/java/com/example/AppUpdateCheckerTest.kt`, `AppApkDownloaderTest.kt`, `ApkInstallerTest.kt`.
- `app/proguard-rules.pro` is **not** modified: existing rules (lines 25–40) already keep Moshi codegen adapters and Retrofit signatures.

---

### Task 1: DTO, availability rule, and error mapping

**Files:**
- Create: `app/src/main/java/com/example/network/AppUpdateInfo.kt`
- Create: `app/src/main/java/com/example/utils/AppUpdateChecker.kt`
- Test: `app/src/test/java/com/example/AppUpdateCheckerTest.kt`

**Interfaces:**
- Consumes: nothing (first task).
- Produces:
  - `AppUpdateInfo(versionCode: Int, versionName: String, apkUrl: String, changelog: String? = null, sha256: String? = null)` in `com.example.network`, `@JsonClass(generateAdapter = true)` like `OpenFoodFactsResponse`.
  - `AppUpdateChecker.isUpdateAvailable(currentVersionCode: Int, remote: AppUpdateInfo): Boolean`
  - `AppUpdateChecker.friendlyMessage(error: Throwable): String`

- [ ] **Step 1: Write the failing test**

```kotlin
package com.example

import com.example.network.AppUpdateInfo
import com.example.utils.AppUpdateChecker
import com.squareup.moshi.Moshi
import java.net.UnknownHostException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class AppUpdateCheckerTest {

    private fun info(versionCode: Int) = AppUpdateInfo(
        versionCode = versionCode,
        versionName = "x",
        apkUrl = "https://example.invalid/app.apk"
    )

    @Test
    fun `version distante superieure est proposee`() {
        assertTrue(AppUpdateChecker.isUpdateAvailable(16, info(17)))
    }

    @Test
    fun `version distante egale ou inferieure n est pas proposee`() {
        assertFalse(AppUpdateChecker.isUpdateAvailable(16, info(16)))
        assertFalse(AppUpdateChecker.isUpdateAvailable(16, info(15)))
    }

    @Test
    fun `hors ligne donne un message connexion sans detail technique`() {
        val msg = AppUpdateChecker.friendlyMessage(UnknownHostException())
        assertTrue(msg.contains("Pas de connexion internet"))
        assertFalse(msg.contains("UnknownHostException"))
    }

    @Test
    fun `erreur 404 donne un message avec le code`() {
        val httpError = HttpException(Response.error<Any>(404, "".toResponseBody()))
        val msg = AppUpdateChecker.friendlyMessage(httpError)
        assertTrue(msg.contains("404"))
        assertTrue(msg.contains("introuvables"))
    }

    @Test
    fun `parsing json complet et champs optionnels absents`() {
        val adapter = Moshi.Builder().build().adapter(AppUpdateInfo::class.java)
        val full = """{"versionCode":17,"versionName":"4.9","apkUrl":"https://x/app.apk","changelog":"Nouveautes","sha256":"abc"}"""
        val parsedFull = adapter.fromJson(full)!!
        assertEquals(17, parsedFull.versionCode)
        assertEquals("4.9", parsedFull.versionName)
        assertEquals("https://x/app.apk", parsedFull.apkUrl)
        assertEquals("Nouveautes", parsedFull.changelog)
        assertEquals("abc", parsedFull.sha256)

        val minimal = """{"versionCode":17,"versionName":"4.9","apkUrl":"https://x/app.apk"}"""
        val parsedMinimal = adapter.fromJson(minimal)!!
        assertEquals(null, parsedMinimal.changelog)
        assertEquals(null, parsedMinimal.sha256)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.AppUpdateCheckerTest"`
Expected: FAIL — unresolved references `AppUpdateInfo` / `AppUpdateChecker`.

- [ ] **Step 3: Implement `AppUpdateInfo` and `AppUpdateChecker`**

`AppUpdateChecker` body is fixed by the test assertions: `isUpdateAvailable` is the `>` comparison from Global Constraints; `friendlyMessage` maps `UnknownHostException` to a string containing `Pas de connexion internet`, `HttpException` to a string containing the HTTP code and `introuvables`, and any other `Throwable` to a string containing `Vérification impossible` (append `error.localizedMessage` only if non-null). The 404 branch must not leak the raw URL or exception class name.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.AppUpdateCheckerTest"`
Expected: PASS (5 tests). If the parsing test fails because no generated adapter is found, stop and report — do not add reflective fallback silently.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/network/AppUpdateInfo.kt app/src/main/java/com/example/utils/AppUpdateChecker.kt app/src/test/java/com/example/AppUpdateCheckerTest.kt
git commit -m "feat(update): DTO update.json, règle de version et messages d'erreur"
```

---

### Task 2: Network wiring, permission, and FileProvider cache path

**Files:**
- Create: `app/src/main/java/com/example/network/AppUpdateService.kt`
- Modify: `app/src/main/java/com/example/network/NetworkModule.kt`
- Modify: `app/src/main/AndroidManifest.xml:7`
- Modify: `app/src/main/res/xml/file_paths.xml`

**Interfaces:**
- Consumes: `AppUpdateInfo` (Task 1).
- Produces:
  - `AppUpdateService.fetchLatest(): AppUpdateInfo` (suspend), `@GET("cannes94/Courses-Sync/main/update.json")`.
  - `NetworkModule.appUpdateService: AppUpdateService`
  - `NetworkModule.downloadClient: OkHttpClient` — connect 30 s, read 120 s, write 30 s, **no** logging interceptor.

- [ ] **Step 1: Create the service and wiring**

In `NetworkModule`, add next to the Gemini Retrofit (reuse the existing `moshi` and `client` for the JSON call; the client defaults are fine for a tiny file):

```kotlin
private const val UPDATE_BASE_URL = "https://raw.githubusercontent.com/"

private val updateRetrofit = Retrofit.Builder()
    .baseUrl(UPDATE_BASE_URL)
    .client(client)
    .addConverterFactory(MoshiConverterFactory.create(moshi))
    .build()

val appUpdateService: AppUpdateService by lazy {
    updateRetrofit.create(AppUpdateService::class.java)
}

// APK bytes must never go through the logging interceptor (even in debug).
val downloadClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
    .readTimeout(120, java.util.concurrent.TimeUnit.SECONDS)
    .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
    .build()
```

- [ ] **Step 2: Manifest permission and cache path**

Add after `INTERNET` (manifest line 7):
`<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />`

Resulting `app/src/main/res/xml/file_paths.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<paths>
    <external-files-path name="my_images" path="Pictures/" />
    <cache-path name="apk_updates" path="updates/" />
</paths>
```

- [ ] **Step 3: Verify the build and existing tests**

Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass. Confirm the manifest merge contains `REQUEST_INSTALL_PACKAGES` (inspect `app/build/outputs/logs/manifest-merger-debug-report.txt` if unsure).
(Run the two Gradle commands in separate calls if the shell balks at the combined command.)

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/example/network/AppUpdateService.kt app/src/main/java/com/example/network/NetworkModule.kt app/src/main/AndroidManifest.xml app/src/main/res/xml/file_paths.xml
git commit -m "feat(update): service update.json, client de téléchargement, permission d'installation"
```

---

### Task 3: APK downloader with progress and SHA-256

**Files:**
- Create: `app/src/main/java/com/example/network/AppApkDownloader.kt`
- Test: `app/src/test/java/com/example/AppApkDownloaderTest.kt`

**Interfaces:**
- Consumes: `NetworkModule.downloadClient` (Task 2).
- Produces:
  - `suspend fun downloadApk(context: Context, url: String, expectedSha256: String?, onProgress: (bytesRead: Long, totalBytes: Long) -> Unit): File`
  - `fun sha256Hex(file: File): String` (lowercase hex)
  - `fun matchesSha256(file: File, expectedSha256: String?): Boolean` — null/blank expected returns `true`; comparison is trimmed and case-insensitive.

- [ ] **Step 1: Write the failing test**

```kotlin
package com.example

import com.example.network.AppApkDownloader
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppApkDownloaderTest {

    @Test
    fun `sha256 de abc est la valeur connue`() {
        val file = File.createTempFile("sha", ".bin")
        file.writeBytes("abc".toByteArray())
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            AppApkDownloader.sha256Hex(file)
        )
        file.delete()
    }

    @Test
    fun `matchesSha256 insensible a la casse et null accepte`() {
        val file = File.createTempFile("sha", ".bin")
        file.writeBytes("abc".toByteArray())
        assertTrue(AppApkDownloader.matchesSha256(file, "BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD"))
        assertTrue(AppApkDownloader.matchesSha256(file, null))
        assertTrue(AppApkDownloader.matchesSha256(file, "  "))
        assertFalse(AppApkDownloader.matchesSha256(file, "0000"))
        file.delete()
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.AppApkDownloaderTest"`
Expected: FAIL — unresolved `AppApkDownloader`.

- [ ] **Step 3: Implement `AppApkDownloader`**

Locked behavior (the test only pins the two helpers; these guards pin the download):

- Whole body inside `withContext(Dispatchers.IO)`; request executed with `NetworkModule.downloadClient.newCall(...).execute()`.
- Destination: `File(File(context.cacheDir, "updates").apply { mkdirs() }, "update.apk")` (overwrite previous attempt).
- `!response.isSuccessful` → throw `IOException("Téléchargement impossible (HTTP <code>)")`; null body → `IOException`.
- Copy with an 8 KB buffer, invoking `onProgress(bytesRead, totalBytes)` after each chunk (`totalBytes = body.contentLength()`, may be `-1`).
- After the loop: if `totalBytes > 0 && bytesRead != totalBytes` → delete file, throw `IOException("Téléchargement incomplet")`.
- If `!matchesSha256(file, expectedSha256)` → delete file, throw `IOException("Fichier téléchargé corrompu (SHA-256 différent)")`.
- On success return the `File`. Callers never install a file that threw.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.AppApkDownloaderTest"`
Expected: PASS (2 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/network/AppApkDownloader.kt app/src/test/java/com/example/AppApkDownloaderTest.kt
git commit -m "feat(update): téléchargement APK avec progression et contrôle SHA-256"
```

---

### Task 4: Install intent helpers (Android 8+ permission flow)

**Files:**
- Create: `app/src/main/java/com/example/utils/ApkInstaller.kt`
- Test: `app/src/test/java/com/example/ApkInstallerTest.kt`

**Interfaces:**
- Consumes: nothing; produces the only seam Task 5 uses to launch installation.
- Produces:
  - `fun canRequestInstalls(context: Context): Boolean` = `Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()`
  - `fun buildInstallIntent(context: Context, apkFile: File): Intent`
  - `fun buildManageUnknownSourcesIntent(context: Context): Intent`

- [ ] **Step 1: Write the failing Robolectric test**

Copy the runner/config annotations from the existing Robolectric tests (`@RunWith(RobolectricTestRunner::class)`, `@Config(sdk = [36])`) and retrieve the `Context` the same way those tests do. Assertions:

```kotlin
@Test
fun `intent d installation vise le package-archive via FileProvider`() {
    val intent = ApkInstaller.buildInstallIntent(context, File(context.cacheDir, "updates/update.apk"))
    assertEquals(Intent.ACTION_VIEW, intent.action)
    assertEquals("application/vnd.android.package-archive", intent.type)
    assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    assertTrue(intent.data.toString().startsWith("content://"))
    assertTrue(intent.data.toString().contains("/apk_updates/update.apk"))
}

@Test
fun `intent de reglage cible cette application`() {
    val intent = ApkInstaller.buildManageUnknownSourcesIntent(context)
    assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, intent.action)
    assertEquals(Uri.parse("package:" + context.packageName), intent.data)
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.ApkInstallerTest"`
Expected: FAIL — unresolved `ApkInstaller`.

- [ ] **Step 3: Implement `ApkInstaller`**

`buildInstallIntent`: `FileProvider.getUriForFile(context, context.packageName + ".provider", apkFile)` (same authority pattern as `TimouScreen`), `Intent(Intent.ACTION_VIEW).apply { setDataAndType(uri, "application/vnd.android.package-archive"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }`.
`buildManageUnknownSourcesIntent`: `Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))`.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.ApkInstallerTest"`
Expected: PASS (2 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/utils/ApkInstaller.kt app/src/test/java/com/example/ApkInstallerTest.kt
git commit -m "feat(update): intents d'installation APK et d'autorisation Android 8+"
```

---

### Task 5: SettingsDialog "Mise à jour" section

**Files:**
- Modify: `app/src/main/java/com/example/ui/components/SettingsDialog.kt` (only file)

**Interfaces:**
- Consumes: `NetworkModule.appUpdateService` (Task 2), `AppUpdateChecker.isUpdateAvailable/friendlyMessage` (Task 1), `AppApkDownloader.downloadApk` (Task 3), `ApkInstaller.canRequestInstalls/buildInstallIntent/buildManageUnknownSourcesIntent` (Task 4), `BuildConfig.VERSION_NAME/VERSION_CODE` (already generated).
- Produces: user-visible section; no API used by other tasks.

- [ ] **Step 1: Add state and the permission launcher**

Inside `SettingsDialog`, alongside the existing `remember` states (lines 39–41), add exactly:

```kotlin
val scope = rememberCoroutineScope()
var isChecking by remember { mutableStateOf(false) }
var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
var updateStatusText by remember { mutableStateOf<String?>(null) }
var updateErrorText by remember { mutableStateOf<String?>(null) }
var downloadPercent by remember { mutableStateOf<Int?>(null) } // null = pas de téléchargement, -1 = indéterminé
var pendingApkFile by remember { mutableStateOf<java.io.File?>(null) }
```

And the launcher (before the `AlertDialog`), which resumes installation after the unknown-sources screen:

```kotlin
val installPermissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.StartActivityForResult()
) {
    val file = pendingApkFile
    if (file != null && ApkInstaller.canRequestInstalls(context)) {
        context.startActivity(ApkInstaller.buildInstallIntent(context, file))
    } else if (file != null) {
        updateErrorText = "Autorisation d'installation refusée : la mise à jour ne peut pas être installée."
    }
}
fun launchInstall(file: java.io.File) {
    pendingApkFile = file
    if (ApkInstaller.canRequestInstalls(context)) {
        context.startActivity(ApkInstaller.buildInstallIntent(context, file))
    } else {
        installPermissionLauncher.launch(ApkInstaller.buildManageUnknownSourcesIntent(context))
    }
}
```

- [ ] **Step 2: Insert the section UI**

Insert after the existing `HorizontalDivider()` at line 152 and before `// Category Log Section` (line 154), inside the same scrolling `Column`:

- Heading row: `Text("Mise à jour de l'application", ...)` styled like the journal heading (`labelLarge`/Bold).
- `Text("Version actuelle : ${BuildConfig.VERSION_NAME}")`.
- A single primary button whose label/enabled state follows the state:
  - default: `Vérifier les mises à jour`, enabled when not checking and not downloading;
  - checking: `Vérification…`, disabled, with a small `CircularProgressIndicator` next to it;
  - update available: `Télécharger la version ${info.versionName}`, enabled;
  - downloading: `Téléchargement… ${percent}%` (or without % when indeterminate), disabled.
- When `availableUpdate != null`: `changelog` text (only if non-blank) above the button.
- When downloading: `LinearProgressIndicator` (determinate if percent in 0..100, indeterminate if -1).
- `updateStatusText` in `bodySmall/onSurfaceVariant` (used for `Vous êtes à jour (version X)`).
- `updateErrorText` in `bodySmall` with `MaterialTheme.colorScheme.error`.
- Icon: `Icons.Default.Refresh` if it resolves with the project's icon set; if compilation says it does not exist, drop the icon and keep text only (do not add a dependency). No other section (model, journal, `Enregistrer`/`Fermer`) changes.

- [ ] **Step 3: Wire check, download, and install**

- Check click: `scope.launch { isChecking = true; updateErrorText = null; try { val remote = NetworkModule.appUpdateService.fetchLatest(); if (AppUpdateChecker.isUpdateAvailable(BuildConfig.VERSION_CODE, remote)) { availableUpdate = remote; updateStatusText = null } else { availableUpdate = null; updateStatusText = "Vous êtes à jour (version ${BuildConfig.VERSION_NAME})" } } catch (e: Exception) { updateErrorText = AppUpdateChecker.friendlyMessage(e) } finally { isChecking = false } }`
- Download click: `scope.launch { downloadPercent = 0; updateErrorText = null; try { val info = availableUpdate ?: return@launch; val file = AppApkDownloader.downloadApk(context, info.apkUrl, info.sha256) { read, total -> downloadPercent = if (total > 0) ((read * 100) / total).toInt() else -1 }; availableUpdate = null; updateStatusText = "Téléchargement terminé : installation…"; launchInstall(file) } catch (e: Exception) { updateErrorText = "Téléchargement impossible : ${e.localizedMessage ?: "réessayez"}" } finally { downloadPercent = null } }`
- The dialog must stay open during check/download (existing behavior; closing cancels the coroutine — accepted v1 limit from the spec). The check/download buttons being disabled in their respective states prevents double-tap races.

- [ ] **Step 4: Verify**

Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
Expected: BUILD SUCCESSFUL, all existing + new tests pass. Manual device pass (on the user's phone, documented in Task 6): tap "Vérifier…" offline (error text), online with the initial `update.json` ("Vous êtes à jour"), then with a published 4.9 (proposal → download → installer, including the unknown-sources detour if not yet granted).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/ui/components/SettingsDialog.kt
git commit -m "feat(update): section vérification manuelle dans les Paramètres"
```

---

### Task 6: Version 5.0 bump, `update.json` initial state, and release procedure

**Files:**
- Modify: `app/build.gradle.kts:20-21` (versionCode 17, versionName "5.0")
- Create: `update.json`
- Create: `docs/mises-a-jour.md`

**Interfaces:**
- Consumes: Tasks 1–5 (nothing else depends on release).
- Produces: the live no-op remote file matching the shipped 5.0 and the human release checklist.

- [ ] **Step 1: Bump the app version to 5.0**

In `app/build.gradle.kts` set `versionCode = 17` and `versionName = "5.0"`. Note for the commit: this file also carries the user's pre-existing unstaged 15/"4.7" → 16/"4.8" hunk on the same lines; staging the file lands the combined final state 17/"5.0", which is correct (see ledger ruling).

- [ ] **Step 2: Create `update.json` at the repo root**

```json
{
  "versionCode": 17,
  "versionName": "5.0",
  "apkUrl": "",
  "changelog": "",
  "sha256": ""
}
```

Empty `apkUrl` is safe: code 17 is never `>` the installed code 17 of 5.0 — and 5.0 (code 17) is the first build containing the checker, so no older checker build exists that could read this file and act on it.

Validate it parses (PowerShell: `Get-Content update.json -Raw | ConvertFrom-Json`) and matches the `AppUpdateInfo` field names from Task 1.

- [ ] **Step 3: Write `docs/mises-a-jour.md`**

Checklist, in this exact order (APK before JSON):

1. Bump `versionCode` (+1) and `versionName` in `app/build.gradle.kts`.
2. Build the signed release APK with the **same keystore**: set `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`, then `./gradlew :app:assembleRelease` (output `app/build/outputs/apk/release/app-release.apk`).
3. On GitHub, create a Release with tag `v<versionName>` and attach the APK file.
4. Compute its SHA-256: PowerShell `Get-FileHash app\build\outputs\apk\release\app-release.apk -Algorithm SHA256`.
5. Edit `update.json`: new `versionCode`, `versionName`, `apkUrl` = the Release asset download URL, French `changelog`, `sha256` from step 4.
6. Commit + push `update.json` on `main`; wait a few minutes (raw CDN cache) before testing from a phone still on the previous version.
7. Phone test: Paramètres → « Vérifier les mises à jour » → proposal → download (progress bar) → system installer → reopen app and confirm the new version, then re-check shows "Vous êtes à jour".

Include the worked example for the first self-update (5.0/code 17 → 5.1/code 18), the reminder that a differently-signed APK is rejected by Android, and the one-time caveat: phones on 4.8 have no checker yet, so 5.0 must be installed manually once; self-update only works from 5.0 onwards.

- [ ] **Step 4: Final verification**

Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
Expected: BUILD SUCCESSFUL. Then `git status --short` and confirm the change set is only: the new/modified files listed in File Structure, this plan, and the spec — plus the pre-existing unrelated modifications that were already there before this feature.

- [ ] **Step 5: Commit**

```bash
git add app/build.gradle.kts update.json docs/mises-a-jour.md
git commit -m "docs(update): version 5.0, update.json initial et procédure de release"
```

---

## Self-review (done at plan-writing time)

- Spec coverage: manual-only trigger §Intent → Task 5; GitHub+`update.json` §Approches → Tasks 1–2, 6; inline prompt + progress + SHA check §Flux → Tasks 3, 5; Android 8+ permission flow → Task 4 + Task 5 launcher; manifest cache-path/permissions → Task 2; tests §Vérification → Tasks 1, 3, 4 + Task 5/6 builds; release constraints §Contraintes → Task 6 document. Non-goals (no auto check, no forced update, no ignored-version persistence, no new dependency) → Global Constraints + absence of any such task.
- Type consistency: `AppUpdateInfo` fields, `AppUpdateChecker.isUpdateAvailable/friendlyMessage`, `AppApkDownloader.downloadApk(context, url, expectedSha256, onProgress)`, `ApkInstaller.*`, `NetworkModule.appUpdateService/downloadClient` are named identically in every Consumes/Produces block.
- Review Focus: each of the five lines maps to assertions in Tasks 1/3/4 or branches in Task 5.
- Proportion: signatures and assertions are pinned; bodies are left to the implementer except where the spec fixes exact behavior (URLs, timeouts, copy, intent flags).
