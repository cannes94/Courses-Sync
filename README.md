# Course family

Liste de courses partagée en temps réel pour Frédéric et Hélène, avec scan de codes-barres (Open Food Facts), scan de tickets manuscrits (« Timou ») et mode hors ligne.

## Fonctionnalités

- **Liste partagée temps réel** via Firestore, avec bascule par personne (`Frédéric` / `Hélène`) et listes distinctes
- **Mode hors ligne (privé)** : persistance locale Room, synchronisation à la reconnexion
- **Mode Timou** : OCR de tickets manuscrits (Google Cloud Vision) + correction du texte (dictionnaire de produits + seuil adaptatif) + enrichissement Gemini optionnel
- **Scan code-barres** : CameraX + ML Kit, fiche produit Open Food Facts (Nutriscore, NOVA, nutriments)
- Historique des articles archivés avec restauration

## Stack technique

| Domaine | Technologie |
|---|---|
| Langage / UI | Kotlin 2.2, Jetpack Compose (Material 3) |
| Données locales | Room 2.7 (KSP) |
| Réseau | Retrofit 2.12, OkHttp, Moshi (codegen KSP) |
| Cloud | Firebase BOM : Firestore, Firebase AI, App Check (reCAPTCHA) |
| Scan | CameraX 1.5, ML Kit Barcode ; OCR : Google Cloud Vision |
| Tests | JUnit 4, Robolectric, Roborazzi |

## Prérequis

- JDK 21 (le fichier `gradle/gradle-daemon-jvm.properties` fixe la toolchain)
- Android SDK (voir `local.properties`, non commité)

## Configuration

1. Copier `.env.example` vers `.env` et renseigner les clés :
   - `GEMINI_API_KEY` — clé API Google AI Studio
   - `GOOGLE_VISION_API_KEY` — clé API Cloud Vision
   Le plugin Secrets Gradle injecte ces valeurs dans `BuildConfig` (aucune clé dans le dépôt).
2. Placer `google-services.json` (Firebase) dans `app/` — ignoré par git. Sans ce fichier, l'application fonctionne en mode hors ligne local.

## Build et tests

```bash
./gradlew :app:assembleDebug        # build debug
./gradlew :app:testDebugUnitTest    # tests unitaires (JVM + Robolectric)
```

La release est signée via un keystore externe configuré par variables d'environnement :
`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` (voir `app/build.gradle.kts`).

## Structure

```
app/src/main/java/com/example/
├── data/       # Room (AppDatabase, ShoppingItemDao) + ShoppingRepository (sync Firestore)
├── network/    # Services Retrofit : OpenFoodFacts, Cloud Vision, Gemini
├── ui/         # Écrans Compose + ViewModels (+ ui/components réutilisables)
└── utils/      # OcrTextCorrector, ImagePreprocessor, AppSettings
```

## Sécurité

- CI GitHub Actions : scan gitleaks sur chaque push/PR + vérification que `.env.example` ne contient que des placeholders (`.github/workflows/secret-scan.yml`)
- `.env`, `debug.keystore` et `google-services.json` sont ignorés par git

## Identifiants

- `applicationId` : `com.aistudio.courses.xgdfza` — **ne pas modifier** sans régénérer `google-services.json` (Firebase/App Check y sont liés)
