package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.utils.ApkInstaller
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ApkInstallerTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `intent d installation vise le package-archive via FileProvider`() {
        // FileProvider.getUriForFile ne fonctionne pas sous Robolectric sur Windows
        // (séparateur '/' codé en dur dans AndroidX) : on teste l'assemblage de l'intent
        // à partir de l'URI content:// que FileProvider produira sur appareil.
        val contentUri = Uri.parse("content://com.aistudio.courses.xgdfza.provider/apk_updates/update.apk")
        val intent = ApkInstaller.buildInstallIntent(contentUri)
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("application/vnd.android.package-archive", intent.type)
        assertTrue((intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        assertTrue(intent.data.toString().startsWith("content://"))
        assertTrue(intent.data.toString().contains("/apk_updates/update.apk"))
    }

    @Test
    fun `intent de reglage cible cette application`() {
        val intent = ApkInstaller.buildManageUnknownSourcesIntent(context)
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, intent.action)
        assertEquals(Uri.parse("package:" + context.packageName), intent.data)
    }

    @Test
    fun `tryStartInstall retourne false sans lever si le fichier est hors des racines FileProvider`() {
        Shadows.shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        val outside = File(context.filesDir, "hors-racines.apk")
        val started = ApkInstaller.tryStartInstall(context, outside) { }
        assertFalse(started)
    }

    @Test
    fun `tryStartInstall delegue au reglage systeme si autorisation absente`() {
        Shadows.shadowOf(context.packageManager).setCanRequestPackageInstalls(false)
        var capturedAction: String? = null
        val started = ApkInstaller.tryStartInstall(
            context,
            File(context.cacheDir, "updates/update.apk")
        ) { intent ->
            capturedAction = intent.action
        }
        assertTrue(started)
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, capturedAction)
    }
}
