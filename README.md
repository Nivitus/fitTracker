# FitTrack (MVP)

A minimal Android app for tracking calories, protein and body weight.

- **Today**: log foods (name, kcal, protein), see progress bars against your daily goals, one-tap re-add of recent foods.
- **Progress**: log weight once a day, see start / current / change / distance to target, a weight trend chart, and a 7-day calorie + protein summary.
- **Goals**: set daily calorie and protein targets and an optional target weight.

Data is stored only on the phone (SharedPreferences). Uninstalling deletes it.

Stack: Kotlin, Jetpack Compose (Material 3), minSdk 26 (Android 8.0+).

## Build without Android Studio (GitHub Actions)

1. Create a new **public** repo on github.com (e.g. `FitTrack`). Private works too, but then
   downloading from your phone requires being logged in to GitHub.
2. Click **uploading an existing file**, then drag in **everything inside this folder**,
   including the hidden `.github` folder, and commit to `main`.
   - If your file browser hides `.github`: after uploading the rest, go to
     **Add file → Create new file**, name it `.github/workflows/build.yml`, and paste the
     contents of that file.
3. Open the **Actions** tab. The "Build APK" run starts automatically and takes about 4–6 min.
4. When it's green, open **Releases** (right sidebar of the repo) on your phone,
   tap `FitTrack.apk`, and install. Android will ask you to allow installs from your browser once.

Every push to `main` builds a new release. To update, install the new APK over the old one.
Your data is kept because every build is signed with the same key (`app/debug.keystore`).
That key is a debug key with public passwords, which is fine for personal use. For a Play Store
release you'd create a private release key.

## Build locally (optional)

With JDK 17 and the Android command-line SDK installed (`ANDROID_HOME` set):

```bash
gradle assembleDebug        # Gradle 8.9+
adb install app/build/outputs/apk/debug/app-debug.apk
```
