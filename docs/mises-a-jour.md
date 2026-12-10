# Publier une mise à jour de l'application

Comment l'application se met à jour (à partir de la 5.0) :

- **Aucune vérification automatique.** C'est uniquement quand on appuie sur
  « Vérifier les mises à jour » dans les Paramètres que l'application va
  chercher `update.json` à l'adresse
  `https://raw.githubusercontent.com/cannes94/Courses-Sync/main/update.json`
  (fichier à la racine de ce dépôt).
- Si le `versionCode` du fichier est **strictement supérieur** à celui de l'application
  installée, les Paramètres proposent les nouveautés et un bouton
  « Télécharger la version X ».
- Le téléchargement se fait depuis `apkUrl` (l'APK joint à une Release
  GitHub), avec barre de progression et contrôle SHA-256, puis Android ouvre
  son installeur. Sur Android 8+, il faut avoir autorisé l'application à
  installer des applications inconnues (l'application amène elle-même à ce
  réglage système au moment de l'installation).

> ⚠️ **Cas unique de la 5.0 :** les téléphones en 4.8 n'ont pas encore le
> vérificateur, ils ne peuvent donc pas se mettre à jour tout seuls vers la
> 5.0. Installez la 5.0 manuellement une fois (APK de la Release téléchargé
> dans le navigateur du téléphone, ou copie du fichier). À partir de la 5.0,
> toutes les mises à jour suivantes passent par la procédure ci-dessous.

## Variante actuelle de ce poste : builds debug signés sur ce PC

Les téléphones de la famille ont été installés avec des builds **debug**
(bouton Run d'Android Studio, signés par la clé debug de ce PC,
`C:\Users\canne\.android\debug.keystore`). Pour que la 5.0 s'installe
par-dessus la 4.8 sans désinstaller, elle doit être signée avec la **même**
clé debug : on continue donc en builds debug assemblés sur ce PC.

- **Sauvegardez `C:\Users\canne\.android\debug.keystore`** dans un endroit sûr
  (hors du dépôt, jamais commité) : si ce fichier disparaît (réinstallation
  du PC), plus aucun APK construit ensuite ne pourra mettre à jour les
  téléphones, et il faudra tout désinstaller pour repartir sur une nouvelle
  clé.
- À chaque release, remplacez les étapes 2–3 de la checklist ci-dessous par :
  1. `./gradlew :app:assembleDebug` → `app\build\outputs\apk\debug\app-debug.apk`
  2. Release GitHub `vX.Y` avec **ce fichier** joint (l'asset s'appellera
     `app-debug.apk`, donc `apkUrl` dans `update.json` =
     `https://github.com/cannes94/Courses-Sync/releases/download/vX.Y/app-debug.apk`)
  3. SHA-256 calculé sur ce fichier-là.
- Le SHA-256 de l'APK 5.0 publié le 2026-12-10 (48,7 Mo) est
  `674165e7fab5fa7b735b31bd2bdb6ae2f8eee0b0a1f571ef0a93995dc1e3cf51`
  (repère d'identification du fichier publié).
- Passer un jour en vraie release signée reste possible : créer un keystore
  upload, publier la release correspondante, et désinstaller une fois les
  anciennes installs debug sur chaque téléphone.

## Checklist pour chaque nouvelle version

Dans cet ordre — **l'APK d'abord, le JSON ensuite** (sinon l'application
proposerait un lien qui n'existe pas encore).

### 1. Passer le numéro de version

Dans `app/build.gradle.kts`, incrémentez les deux lignes :

```kotlin
versionCode = 18        // +1 à chaque release, sans exception
versionName = "5.1"     // nom affiché
```

(`versionCode` est le seul numéro qui compte pour décider qu'une mise à jour
existe : il doit toujours augmenter.)

### 2. Construire l'APK signé avec le même keystore

L'APK doit être signé avec **exactement le même keystore** que la version
déjà installée, sinon Android refuse l'installation (« application non
installée » / conflit de signature). Le keystore est déjà configuré dans
`app/build.gradle.kts` via des variables d'environnement — ne les commitez
jamais dans le dépôt.

Dans PowerShell, avant le build :

```powershell
$env:KEYSTORE_PATH = "C:\chemin\vers\my-upload-key.jks"
$env:STORE_PASSWORD = "..."
$env:KEY_PASSWORD = "..."
./gradlew :app:assembleRelease
```

APK produit : `app/build/outputs/apk/release/app-release.apk`

### 3. Publier la Release GitHub avec l'APK

Sur github.com, dépôt `cannes94/Courses-Sync` → **Releases** → **Draft a new
release** :

- Tag : `v5.1` (reprendre `versionName`)
- Joindre le fichier `app-release.apk` comme asset
- Publier la release

L'URL de téléchargement de l'asset aura cette forme :

```
https://github.com/cannes94/Courses-Sync/releases/download/v5.1/app-release.apk
```

### 4. Calculer le SHA-256 de l'APK publié

Sur **le fichier exact joint à la release** :

```powershell
Get-FileHash app\build\outputs\apk\release\app-release.apk -Algorithm SHA256
```

### 5. Mettre à jour `update.json` à la racine du dépôt

Exemple pour la 5.1 :

```json
{
  "versionCode": 18,
  "versionName": "5.1",
  "apkUrl": "https://github.com/cannes94/Courses-Sync/releases/download/v5.1/app-release.apk",
  "changelog": "Nouveautés de la 5.1, en français, une ou deux phrases.",
  "sha256": "COLLER_LA_VALEUR_DE_L'ÉTAPE_4"
}
```

### 6. Pousser sur `main` et attendre

Commitez `update.json` (et le bump de version de l'étape 1) puis poussez sur
`main`. Le fichier brut est servi via un CDN : attendez **quelques minutes**
avant le test téléphone, sinon l'ancienne version du fichier peut encore
être en cache. Vérifiez dans le navigateur que
`https://raw.githubusercontent.com/cannes94/Courses-Sync/main/update.json`
montre bien la nouvelle version.

### 7. Tester sur un téléphone encore en version précédente

1. Ouvrir les Paramètres → « Vérifier les mises à jour ».
2. La nouvelle version et ses nouveautés sont proposées.
3. Toucher « Télécharger la version X » → la progression s'affiche.
4. L'installeur Android s'ouvre (avec, la première fois, l'autorisation
   « installer des applications inconnues » pour l'application).
5. Après installation, rouvrir l'application : le numéro de version a changé,
   et « Vérifier les mises à jour » répond « Vous êtes à jour ».

## Exemple complet : première auto-mise à jour (5.0 → 5.1)

- `versionCode` 17 → 18, `versionName` `"5.0"` → `"5.1"`
- Release GitHub `v5.1` avec `app-release.apk` joint
- SHA-256 calculé sur cet APK
- `update.json` : code 18, APK 5.1, `apkUrl` vers l'asset `v5.1`, nouveautés
  en français, SHA-256 de l'étape précédente
- Push sur `main`, attente du CDN, test depuis un téléphone en 5.0

## Dépannage

| Symptôme | Vérifier |
|---|---|
| « Vous êtes à jour » alors qu'une version existe | `versionCode` dans `update.json` > celui installé ? URL brute correcte dans le navigateur ? Cache CDN pas encore expiré (attendre, réessayer) ? |
| Erreur « téléchargement impossible (HTTP 404) » | `apkUrl` pointe exactement sur l'asset de la Release (nom de fichier et tag identiques) |
| Erreur « fichier corrompu (SHA-256 différent) » | Le hash du JSON ne correspond pas à l'APK téléchargé : recalculer le SHA-256 sur le fichier joint à la Release (pas un autre build) et corriger `update.json` |
| Android refuse d'installer / « package en conflit » | APK signé avec un autre keystore que la version installée : reconstruire avec le keystore release habituel |
| Rien ne se passe au tap « Vérifier » hors-ligne | Normal : message « Pas de connexion internet… » ; réessayer avec du réseau |
