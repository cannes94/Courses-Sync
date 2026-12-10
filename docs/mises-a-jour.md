# Publier une mise à jour de l'application (Google Drive)

Comment l'application se met à jour (à partir de la 5.0) :

- **Aucune vérification automatique.** C'est uniquement quand on appuie sur
  « Vérifier les mises à jour » dans les Paramètres que l'application va
  chercher `update.json` sur Google Drive, à l'adresse
  `https://drive.google.com/uc?export=download&id=<ID_DU_FICHIER_UPDATE_JSON>`.
  L'ID est en dur dans le code (`NetworkModule.UPDATE_JSON_FILE_ID`).
- Si le `versionCode` du JSON est **strictement supérieur** à celui de
  l'application installée, les Paramètres proposent les nouveautés et un
  bouton « Télécharger la version X ».
- Le téléchargement se fait depuis `apkUrl` (un autre fichier Drive, même
  forme de lien), avec barre de progression et contrôle SHA-256, puis Android
  ouvre son installeur. Sur Android 8+, il faut avoir autorisé l'application
  à installer des applications inconnues (l'application amène elle-même à ce
  réglage système au moment de l'installation).

Hébergement retenu : **Google Drive en accès « Toute personne disposant du
lien »** (rien n'est publié sur GitHub). Ce n'est pas du privé au sens
strict — quiconque obtient un lien peut télécharger le fichier — mais rien
n'est indexé ni listé. Conséquence pratique : l'ID du JSON sera présent dans
le code et dans l'APK distribué ; ne poussez pas les commits contenant cet
ID sur le dépôt GitHub public tant qu'il reste public (ou passez le dépôt en
privé avant de pousser).

> ⚠️ **Cas unique de la 5.0 :** les téléphones en 4.8 n'ont pas encore le
> vérificateur, ils ne peuvent donc pas se mettre à jour tout seuls vers la
> 5.0. Installez la 5.0 manuellement une fois (voir « Premier déploiement »
> ci-dessous). À partir de la 5.0, toutes les mises à jour suivantes passent
> par la procédure « Chaque nouvelle version ».

## Builds signés sur ce PC (variante actuelle)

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
- Chaque release se construit ici par `./gradlew :app:assembleDebug`
  → `app\build\outputs\apk\debug\app-debug.apk`.
- Passer un jour en vraie release signée reste possible : créer un keystore
  upload, et désinstaller une fois les anciennes installs debug sur chaque
  téléphone.

## Premier déploiement (5.0) — amorçage des fichiers Drive

L'ID du fichier JSON doit être dans le code avant le build final, et le hash
de l'APK final doit être dans le JSON : on amorce donc en deux temps.

1. **Créer les deux fichiers sur Drive** (un dossier dédié, partage
   « Toute personne disposant du lien », rôle Lecteur, pour chacun) :
   - `update.json` : uploader une copie du fichier `update.json` à la racine
     du dépôt (le contenu sera remplacé ensuite) ;
   - un fichier APK quelconque (par exemple le `app-debug.apk` déjà construit,
     il sera remplacé ensuite).
   Relevez les **IDs** des deux fichiers dans leurs liens de partage
   (`…/file/d/<ID>/…`).
2. **Mettre l'ID du JSON dans le code** : constante
   `NetworkModule.UPDATE_JSON_FILE_ID`, puis reconstruire l'APK final :
   `./gradlew :app:assembleDebug`. Calculer son SHA-256 :
   `Get-FileHash app\build\outputs\apk\debug\app-debug.apk -Algorithm SHA256`.
3. **Remplacer le contenu du fichier APK sur Drive** par cet APK final, sans
   créer un nouveau fichier (gérer les versions du fichier existant) pour
   garder le même ID/lien.
4. **Éditer `update.json`** (Bloc-notes) avec les valeurs finales, par exemple
   pour la 5.0 :
   ```json
   {
     "versionCode": 17,
     "versionName": "5.0",
     "apkUrl": "https://drive.google.com/uc?export=download&id=<ID_APK>",
     "changelog": "",
     "sha256": "<SHA-256 de l'APK final de l'étape 2>"
   }
   ```
   Puis remplacer le contenu du fichier JSON sur Drive par ce fichier
   (même ID).
5. **Valider le lien direct depuis le PC** (indispensable : c'est ce qui
   prouve que Drive sert bien le fichier et non une page de confirmation) :
   ```powershell
   Invoke-WebRequest "https://drive.google.com/uc?export=download&id=<ID_APK>" -OutFile "$env:TEMP\controle.apk"
   Get-FileHash "$env:TEMP\controle.apk" -Algorithm SHA256
   ```
   Le hash téléchargé doit être **identique** à celui de l'étape 2. Si le
   fichier téléchargé est minuscule ou différent, ne déployez pas : Google
   sert une page intermédiaire et il faudra revenir à un autre hébergement.
6. **Installer la 5.0 sur les téléphones** : télécharger l'APK depuis le lien
   Drive (navigateur du téléphone) ou le copier en USB, l'installer
   par-dessus la 4.8 (autoriser « installer des applications inconnues » pour
   le navigateur/Fichiers si Android le demande). Si Android refuse
   (« application non installée », conflit de signature), c'est que l'APK n'a
   pas été construit sur ce PC : reconstruire ici et recommencer l'étape 3.
7. **Valider dans l'app** : ⚙️ Paramètres → « Mise à jour de l'application »
   affiche `Version actuelle : 5.0` → « Vérifier les mises à jour » répond
   « Vous êtes à jour (version 5.0) ». Ce test valide au passage la lecture
   du JSON depuis Drive.

## Chaque nouvelle version (5.1, …)

Dans cet ordre — **l'APK d'abord, le JSON ensuite** :

1. Passer le numéro de version dans `app/build.gradle.kts`
   (ex. `versionCode = 18`, `versionName = "5.1"`).
2. Construire sur ce PC : `./gradlew :app:assembleDebug`, puis calculer le
   SHA-256 du nouvel APK.
3. **Remplacer le contenu du fichier APK sur Drive** par ce nouvel APK
   (même fichier, même ID — l'`apkUrl` ne change donc pas).
4. **Éditer `update.json`** : nouveau `versionCode`/`versionName`, nouveautés
   en français dans `changelog`, nouveau `sha256` (l'`apkUrl` reste le même
   lien Drive). Remplacer le contenu du JSON sur Drive. Le téléphone lit le
   nouveau JSON à la prochaine vérification manuelle — pensez à attendre
   quelques secondes/minutes après le remplacement avant de tester.
5. Tester depuis un téléphone encore en version précédente : Paramètres →
   « Vérifier les mises à jour » → proposition → téléchargement (progression)
   → installeur Android. Les autres téléphones feront de même quand ils
   vérifieront.

## Dépannage

| Symptôme | Vérifier |
|---|---|
| « Vous êtes à jour » alors qu'une version existe | `versionCode` dans le JSON Drive > celui installé ? Le contenu du JSON Drive a bien été remplacé (télécharger le fichier pour contrôler) ? L'APK installé sur le téléphone contient bien le bon ID de JSON (build fait après l'étape « constante ») ? |
| Erreur « page de confirmation » au téléchargement | Google Drive sert une page HTML au lieu du fichier : tester le lien `uc?export=download` depuis le PC (étape 5 du premier déploiement). Si Drive insiste, l'APK est trop gros ou marqué : revenir à un hébergement direct (GitHub Release) pour cette version. |
| Erreur « fichier corrompu (SHA-256 différent) » | Le hash du JSON ne correspond pas au fichier APK présent sur Drive : recalculer le SHA-256 sur le fichier téléchargé depuis Drive (étape 5) et corriger le JSON, ou re-remplacer l'APK Drive par l'APK construit localement. |
| Android refuse d'installer / « package en conflit » | APK signé avec une autre clé que celle de la version installée : reconstruire sur ce PC (clé debug), ou — si la clé debug du PC a changé — désinstaller l'ancienne version du téléphone avant d'installer. |
