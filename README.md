# Personalized Fitness Tracker

An offline-first native Android fitness tracker built with Kotlin and Jetpack Compose.

## Features
- Multiple local profiles with age, sex, height, current weight and body type.
- Workout templates for resistance training, cardio, running, walking, cycling, swimming, jump rope, rowing, sports, mobility and more, plus custom activities.
- Activity-specific inputs: resistance load/sets/reps, jump-rope skips, distance, duration and sport-specific metrics.
- Estimated calories using MET-based calculations and the active profile's body weight.
- Body-weight check-ins and progress-photo capture stored locally on the device.
- Offline storage; no account or cloud sync required.

## Exercise library, calories and weight management (v1.1)
- **Offline exercise library**: 473 named resistance exercises (all major muscle groups; barbell, dumbbell, kettlebell, cable, band, machine, Smith machine, bodyweight, rings, suspension trainer, medicine ball, sandbag, weighted vest and more) with alternative names, primary/secondary muscles, equipment, movement pattern, compound/isolation, difficulty, weighted/unweighted, variations, instructions and safety notes. Also 144 duration activities with 335 intensity levels, each tied to a 2024 Compendium of Physical Activities code. Search by name, alias, muscle, equipment or category, and add your own exercises.
- **Calorie ranges for every activity**: MET or ACSM-equation estimates with your body weight on that day, shown as gross and net ranges. Resistance training is estimated per session from time, effort, rest, exercise mix and style (traditional vs circuit).
- **Food log**: breakfast, lunch, dinner and snacks; calories per serving, per 100 g or as a total; optional macros; frequent foods; saved meals; edit and delete; 7-day history. Nothing is pre-filled.
- **Weight management**: BMR (Mifflin–St Jeor), TDEE, maintenance, daily target and deficit, time to goal, weekly balance, weigh-ins and body measurements. Two exercise-accounting methods are offered and never combined, so exercise is never counted twice.
- **Progress feedback** based on food logs, calorie balance, weight trend, waist and strength trends. Statuses: on track / slower / not enough data / needs attention.
- **Progress graphs**: one variable per graph (weight, intake, exercise calories with uncertainty band, deficit/surplus, duration, frequency, volume, distance, sets, reps, waist, plus per-exercise e1RM/load). Daily, weekly or monthly views over 7 days to all time.
- **20 new avatars** added alongside the original six.
- **Workout sessions**: start an empty workout or a routine and log each set with its own weight and reps. A rest timer vibrates and beeps when rest is over, and the session's real duration feeds the calorie estimate. Starting weights are pre-filled from your last session, an unfinished workout survives the app being closed, and any session can be saved as a routine. Three editable starter routines are included.
- **Backup & restore**: export everything to one JSON file you choose, then restore it with Merge (keep what's on the phone, add what's new) or Replace. A safety copy is kept automatically so the last restore can be undone. Available from the home screen and the Profile tab.
- **kg / lbs**: one global weight-unit setting (Profile → Units) applies to every screen. Every weight box also has its own kg/lbs selector, so either unit can be typed. Data is always stored and calculated in kilograms; switching units never changes your records.

Full method and sources: [docs/CALORIE_METHODOLOGY.md](docs/CALORIE_METHODOLOGY.md).

## Build
GitHub Actions runs the unit tests and builds a debug APK on pushes to main, android-port and fitness-upgrade, and on manual dispatch. Download it from the workflow run's Artifacts section.

## Calorie estimate limitation
Calories are estimates, not measurements. MET values vary with intensity, technique, fitness, terrain and individual physiology. The app displays estimates as estimates and should not be used for medical decisions.

## Privacy
Profiles, workout logs and progress photos are stored locally in the app's private storage. Uninstalling the app or clearing its data removes this information. There is no cloud backup or cross-device sync in this initial release.
