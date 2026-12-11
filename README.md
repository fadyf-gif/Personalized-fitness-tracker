# Personalized Fitness Tracker

## Platforms
- Android: Jetpack Compose application.
- Windows: Compose for Desktop application in `desktopApp`.
- Shared Kotlin models and training templates: `shared`.

## Run the Windows app
1. Install JDK 17 (Temurin recommended).
2. Install Android Studio or IntelliJ IDEA and open this repository as a Gradle project.
3. Allow Gradle to sync and download dependencies.
4. Run the Gradle task `desktopApp > Tasks > compose desktop > run`, or run:
   `gradle :desktopApp:run`
5. To create a Windows installer, run:
   `gradle :desktopApp:packageMsi`

The MSI is generated under `desktopApp/build/compose/binaries/main/msi/`.

Workout history is stored locally at:
`%USERPROFILE%\\.personalized-fitness-tracker\\workouts.json`

## Shared code
Both platforms use the same workout data models and training-template catalogue in:
`shared/src/main/kotlin/com/fady/fitness/shared/FitnessModels.kt`

Add or modify a training template there and it becomes available to both Android and Windows. The platform interfaces and persistence are still separate; this first Windows version is a development companion, not yet a complete one-to-one port of every Android screen.

## GitHub Actions
- Android APK: built on pushes to `main` and `windows-desktop-dev`.
- Windows MSI: built on pushes to `windows-desktop-dev`.
