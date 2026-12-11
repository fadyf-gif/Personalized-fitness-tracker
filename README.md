# Personalized Fitness Tracker

## Platforms
- Android: Jetpack Compose application.
- Windows: standalone portable desktop application.
- Shared Kotlin models, training templates, and calorie estimation: `shared`.

## Run the Windows app without installing it
GitHub Actions creates a self-contained ZIP containing the Windows application and its Java runtime.

1. Download `Personalized-Fitness-Tracker-Windows-Portable.zip` from the latest successful **Build portable Windows app** workflow run.
2. Extract the ZIP to any folder (for example, Desktop or Documents).
3. Open the extracted folder and double-click `Personalized Fitness Tracker.exe`.

No setup wizard, administrator permission, Java installation, or system-wide installation is required. Keep the extracted application folder together; do not move the EXE out of it because it needs the adjacent runtime and application files.

The app stores workout history locally at:
`%USERPROFILE%\\.personalized-fitness-tracker\\workouts.json`

## Build locally
1. Install JDK 17 (Temurin recommended).
2. Open the repository as a Gradle project in Android Studio or IntelliJ IDEA.
3. Run `gradle :desktopApp:createDistributable`.

The self-contained Windows app image is generated under:
`desktopApp/build/compose/binaries/main/app/`

## Shared code
Both platforms use the same workout data models, training-template catalogue, and MET-based calorie-estimation function in:
`shared/src/main/kotlin/com/fady/fitness/shared/FitnessModels.kt`

The Windows version now has a PS4-inspired dark interface with three sections: Profile (photo capture/import, built-in illustrated avatars, measurements, BMI and estimated maintenance-calorie range), Training (searchable named exercise catalogue, custom exercises, backdated entries, per-set rep fields and total-rep calculation), and Progress (per-exercise time-series graph). Profile and workout data are stored locally. The Windows interface is being built and verified through GitHub Actions.

## GitHub Actions
- Android APK: built on pushes to `main` and `windows-desktop-dev`.
- Windows portable ZIP: built on pushes to `windows-desktop-dev`.
