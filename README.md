# Personalized Fitness Tracker

An offline-first native Android fitness tracker built with Kotlin and Jetpack Compose.

## Features
- Multiple local profiles with age, sex, height, current weight and body type.
- Workout templates for resistance training, cardio, running, walking, cycling, swimming, jump rope, rowing, sports, mobility and more, plus custom activities.
- Activity-specific inputs: resistance load/sets/reps, jump-rope skips, distance, duration and sport-specific metrics.
- Estimated calories using MET-based calculations and the active profile's body weight.
- Dashboard with a 7-day calorie chart and workout history.
- Body-weight check-ins and progress-photo capture stored locally on the device.
- Offline storage; no account or cloud sync required.

## Build
GitHub Actions builds a debug APK on pushes to the main branch and on manual dispatch. Download it from the workflow run's Artifacts section.

## Calorie estimate limitation
Calories are estimates, not measurements. MET values vary with intensity, technique, fitness, terrain and individual physiology. The app displays estimates as estimates and should not be used for medical decisions.

## Privacy
Profiles, workout logs and progress photos are stored locally in the app's private storage. Uninstalling the app or clearing its data removes this information. There is no cloud backup or cross-device sync in this initial release.
