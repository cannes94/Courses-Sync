# Mise à jour manuelle de l'APK via GitHub — design

Date : 2026-12-10
Statut : implémenté (merge local dans `main`, non poussé)

> **Amendement 2026-12-10 (décision utilisateur, post-implémentation) :**
> l'hébergement retenu n'est plus GitHub Releases mais **Google Drive en
> accès « Toute personne disposant du lien »** : `update.json` et l'APK vivent
> sur Drive (IDs dans le code / dans le JSON), rien n'est posté sur GitHub.
> La vérification lit `https://drive.google.com/uc?export=download&id=<ID>`
> et le téléchargeur détecte une éventuelle page HTML d'interstitiel Drive
> (`isDirectFileResponse`). La procédure à suivre est décrite dans
> `docs/mises-a-jour.md`. Le reste du présent design reste applicable.

## Intent

Permettre à l'utilisateur de vérifier, **uniquement à la demande** depuis les
Paramètres de l'application, si une version plus récente existe sur le cloud.
Si oui, l'application lui propose de télécharger le nouvel APK puis de lancer
l'installation Android. Aucune vérification automatique au lancement ni en
arrière-plan.

## Contexte vérifié dans le projet

- Android natif Kotlin / Jetpack Compose, module unique `:app`.
- Version actuelle : `versionCode = 16`, `versionName = "4.8"`
  (`app/build.gradle.kts:20-21`).
- Paramètres = `ui/components/SettingsDialog.kt` (un `AlertDialog` ouvert
  depuis `ShoppingListScreen`), état local `remember`, stockage
  SharedPreferences (`utils/AppSettings.kt`), feedback par `Toast`.
  Le bouton `Enregistrer` ferme le dialog : la vérification doit donc être un
  bouton autonome dans le corps du dialog, pas le bouton de confirmation.
- Réseau existant : Retrofit + OkHttp + Moshi (`network/NetworkModule.kt`),
  clients privés, pattern service + DTO Moshi déjà en place.
- `INTERNET` déjà déclarée ; `FileProvider` déjà déclaré
  (`${applicationId}.provider`) mais `res/xml/file_paths.xml` ne contient que
  `Pictures/` : un APK en `cacheDir` sera refusé tant que `<cache-path>`
  n'est pas ajouté.
- Signature release via keystore externe (variables d'environnement) déjà en
  place dans `app/build.gradle.kts`.
- Dépôt GitHub `cannes94/Courses-Sync` **public** (vérifié via l'API GitHub),
  ce qui rend GitHub Releases utilisable gratuitement, sans token dans l'app.
- Aucune logique de mise à jour existante.

## Approches considérées

1. **GitHub Releases + `update.json` à la racine du dépôt (retenue)**
   L'APK est joint à une Release GitHub ; un `update.json` commité sur
   `main`, servi par `raw.githubusercontent.com`, contient `versionCode`,
   `versionName`, `apkUrl`, `changelog` et `sha256`.
   - Pour : comparaison fiable sur le `versionCode` entier ; nouveautés et
     intégrité (SHA-256) explicites ; gratuit ; pas de serveur à maintenir ;
     pas de limite d'API GitHub.
   - Contre : mettre à jour `update.json` (et le pusher) à chaque release,
     après avoir publié l'APK. Procédure écrite fournie (voir ci-dessous).
2. **GitHub Releases via l'API uniquement** (`releases/latest`)
   - Pour : aucun fichier à maintenir.
   - Contre : pas de `versionCode` dans la réponse ; comparaison sur le nom
     de version à parser (`4.8`, `4.9`, `4.10`…), plus fragile.
3. **Firebase Storage + document Firestore de config**
   - Pour : cohérent avec Firestore déjà utilisé ; dépôt pouvant redevenir privé.
   - Contre : activer Storage, écrire les règles de sécurité, URL tokenisées ;
     plus de mise en place pour un bénéfice nul tant que le dépôt est public.
4. Écartées : Google Drive (liens instables, écrans d'avertissement) et
   serveur/bucket personnel (compte et exploitation en plus, sans gain ici).

## Design retenu

### Flux utilisateur (100 % manuel)

1. L'utilisateur ouvre les Paramètres et tape **« Vérifier les mises à jour »**.
2. L'app télécharge `update.json` et compare :
   `distant.versionCode > BuildConfig.VERSION_CODE`.
3. Si à jour : message « Vous êtes à jour (version 4.8) ».
4. Si version plus récente : la section affiche la nouvelle version et ses
   nouveautés (`changelog`), avec un bouton **« Télécharger la version X »**.
5. Téléchargement avec progression (`LinearProgressIndicator` + %), APK écrit
   dans `cacheDir/updates/update.apk`, SHA-256 vérifié si présent dans le JSON
   (en cas de mismatch : fichier supprimé, erreur affichée, aucun install).
6. Installation : Android 8+ sans autorisation d'installation → écran système
   `ACTION_MANAGE_UNKNOWN_APP_SOURCES` pour l'application ; une fois
   l'autorisation donnée (ou sur Android < 8), l'installeur système est
   lancé sur l'URI `FileProvider` de l'APK
   (`ACTION_VIEW`, `application/vnd.android.package-archive`).
   Android affiche alors sa propre confirmation d'installation.
7. Erreurs réseau : message explicite dans la section (pattern existant :
   `UnknownHostException` / `HttpException` → texte ami), pas de crash.

Limite assumée v1 : fermer le dialog pendant un téléchargement annule
l'opération (coroutine d'UI). Aucune notification de téléchargement en arrière-plan.

### UI — `SettingsDialog.kt`

Nouvelle section après le divider existant (ligne 152), avant le journal des
catégories, dans la colonne déjà défilante :

- Titre « Mise à jour de l'application »
- « Version actuelle : 4.8 » (`BuildConfig.VERSION_NAME`)
- Bouton « Vérifier les mises à jour » (désactivé pendant la vérification)
- Zone d'état sous le bouton : vérification en cours (indicateur), à jour,
  nouveautés + bouton de téléchargement, progression, ou erreur.

État local `remember` + `rememberCoroutineScope` comme le reste du dialog :
pas de ViewModel nouveau, pas de navigation (il n'y en a pas dans l'app).
Le bouton `Enregistrer` et la fermeture du dialog sont inchangés.

### Réseau

- DTO Moshi (pattern existant, `@JsonClass(generateAdapter = true)`) :
  `versionCode: Int, versionName: String, apkUrl: String,
  changelog: String?, sha256: String?`
- Service Retrofit dédié dans `NetworkModule` (3e Retrofit) :
  `https://raw.githubusercontent.com/cannes94/Courses-Sync/main/update.json`
- Téléchargement APK : streaming OkHttp sur `Dispatchers.IO` (le client
  actuel de `NetworkModule` est privé : l'exposer en lecture seule ou en
  créer un dédié avec des timeouts adaptés aux gros transferts).
- Comparaison de version en fonction pure testable
  (`isUpdateAvailable(currentCode, distant)`), testée en JVM comme
  `GeminiErrorMapperTest`. Aucune dépendance de test nouvelle.

### Android / manifeste

- Ajout de `REQUEST_INSTALL_PACKAGES` au manifest (sideload familial, hors
  Play Store ; déclenché uniquement après le tap explicite de l'utilisateur).
- Ajout de `<cache-path name="apk_updates" path="updates/" />` dans
  `file_paths.xml` (l'APK sera dans `cacheDir/updates/`).
- `minSdk = 24` : conserver le chemin direct pour pré-API 26.
- Vérifier que les règles ProGuard existantes suffisent pour le nouveau DTO
  (elles couvrent déjà Moshi codegen et Retrofit).

### Fichiers touchés

- `app/src/main/java/com/example/ui/components/SettingsDialog.kt` (section)
- `app/src/main/java/com/example/network/` — nouveau service + DTO
  (`AppUpdateService.kt`, `AppUpdateInfo.kt`), `NetworkModule.kt` (3e Retrofit)
- Nouveau helper téléchargement/installation (réseau + intents Android),
  emplacement exact laissé au builder (`network/` ou `utils/`)
- `app/src/main/AndroidManifest.xml` (permission)
- `app/src/main/res/xml/file_paths.xml` (`cache-path`)
- `app/src/test/java/com/example/` — tests unitaires de la comparaison
  (distant supérieur / égal / inférieur) et, si simple, du parsing du DTO
- `update.json` à la racine du dépôt (état initial : version actuelle 4.8,
  pour que rien ne soit proposé tant qu'aucune release n'existe)
- Procédure de release documentée (section README ou `docs/`) — voir ci-dessous

Aucune nouvelle dépendance Gradle. Pas de DataStore, pas de WorkManager.

### Non-objectifs v1

- Aucune vérification automatique (lancement, périodique, badge).
- Pas de demande d'installation forcée : l'utilisateur peut ignorer
  (« Plus tard » = simplement ne pas télécharger).
- Pas de persistance « version ignorée » ni « dernière vérification ».
- Pas de publication Play Store, pas de CI de release automatisée.
- Pas de notification de progression en arrière-plan.

### Contraintes de release (à respecter à chaque version)

1. Incrémenter `versionCode` **et** `versionName` dans `app/build.gradle.kts`.
2. Builder l'APK release **signé avec le même keystore** que la version
   installée (Android refuse sinon) : `./gradlew :app:assembleRelease`
   avec `KEYSTORE_PATH` / `STORE_PASSWORD` / `KEY_PASSWORD`.
3. Créer une Release GitHub (tag `vX.Y`) et joindre l'APK en asset —
   l'ordre compte : l'APK doit exister **avant** le JSON.
4. Calculer le SHA-256 de l'APK (ex. PowerShell `Get-FileHash`).
5. Mettre à jour `update.json` : `versionCode`, `versionName`, `apkUrl`
   (URL de l'asset de la Release), `changelog` en français, `sha256`.
6. Committer et pusher `update.json` sur `main` ; attendre quelques minutes
   (cache CDN de `raw.githubusercontent.com`) avant de tester depuis un
   téléphone en 4.8.

## Vérification prévue

- `./gradlew :app:testDebugUnitTest` (nouveaux tests de comparaison/parsing)
- `./gradlew :app:assembleDebug`
- Test manuel sur appareil (checklist dans la procédure) :
  1. Installer la 4.8, publier une 4.9 (étapes ci-dessus).
  2. Paramètres → « Vérifier les mises à jour » → la 4.9 est proposée.
  3. Télécharger → progression → installation (avec le passage par
     l'autorisation « sources inconnues » sur Android 8+ si pas encore donnée).
  4. Cas « à jour » (re-vérifier après install) et cas hors-ligne (erreur affichée).

## Reste à la charge du builder

- Emplacement/nom exacts du helper de téléchargement et d'installation.
- Icône de la section selon les icônes Material réellement disponibles.
- Timeouts du client de téléchargement ; création ou non du sous-dossier
  `cacheDir/updates/`.
- Forme exacte du message d'erreur réseau (suivre `GeminiErrorMapper`).

## Calls faits par défaut (corrigeables avant approbation)

- Prompt de mise à jour **inline dans la section Paramètres** plutôt qu'un
  second dialog par-dessus le premier.
- Vérification du SHA-256 seulement si le champ est présent dans le JSON.
- `update.json` initial sans effet (version actuelle, aucune URL active).
