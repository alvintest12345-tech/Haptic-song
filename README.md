# Bass Haptics

A minimal, real Android app that captures whatever audio is currently playing
on your phone (Brave/YouTube Music, a local music player, anything using
`USAGE_MEDIA`/`USAGE_GAME`/`USAGE_UNKNOWN`), detects bass hits/beats in real
time via FFT, and fires the vibration motor (with amplitude control on
supported linear haptics) in sync.

## How to build

1. Install **Android Studio** (Koala or newer).
2. `File > Open` this folder.
3. Let Gradle sync — it will offer to generate the Gradle wrapper; accept.
4. Connect a **real device** (Android 10+ / API 29+). Emulators don't
   reliably support playback capture or real haptics — this must be tested on
   physical hardware.
5. Run.

## How it works

- **Capture**: `MediaProjectionManager` triggers a system consent dialog
  (this reuses the "screen capture" permission flow — it's the same API
  Android provides for *audio* capture, it just shares the dialog UI. No
  video is captured or stored, only the raw audio stream).
- `AudioPlaybackCaptureConfiguration` + `AudioRecord` pull 16-bit PCM at
  44.1kHz from whatever's currently playing system audio.
- **Analysis** (`BeatDetector.kt` + `FFT.kt`): each ~46ms frame is windowed
  (Hann), FFT'd, and the energy in the ~20–160Hz bass band is compared
  against a rolling 1-second average with a variance-based adaptive
  threshold. A spike above threshold = a bass hit. A 150ms debounce stops one
  hit from firing twice.
- **Haptics** (`AudioCaptureService.kt`): on each detected hit, fires
  `VibrationEffect.createOneShot()`. If your device's linear motor supports
  `hasAmplitudeControl()` (most modern ones with linear haptics do), the
  vibration strength scales with how strong the bass hit was.

## Known limitations / things you'll likely want to tune

- **DRM-protected streams can't be captured.** Most YouTube Music playback
  through a browser is not DRM-locked in a way that blocks this, but if
  capture silently returns silence, that's the likely cause.
- **Beat detection is a solid baseline, not commercial-grade.** The
  sensitivity slider adjusts the threshold multiplier; you'll want to tune
  `MIN_TRIGGER_INTERVAL_MS`, the bass frequency range, and frame size in
  `BeatDetector.kt` to taste for different genres.
- **Battery/CPU**: continuous FFT analysis + foreground service will drain
  battery faster than idle. Fine for active listening sessions.
- **MediaProjection consent is per-session** — Android requires the user to
  re-approve it each time capture starts (this is an OS-level requirement,
  not something the app can skip).
- Some apps can opt out of playback capture entirely; if a specific app
  produces no vibrations, that app has likely opted out.

## Building via GitHub Actions (no local install needed)

This project includes `.github/workflows/android-build.yml`, which builds a
debug APK in the cloud automatically. Steps:

1. Go to [github.com](https://github.com) and create a free account if you
   don't have one.
2. Click **New repository** (top right "+" icon), name it e.g.
   `bass-haptics`, keep it **Public** or **Private** (either works), don't
   add a README/gitignore (this project already has its own), then
   **Create repository**.
3. On the new repo's page, click **"uploading an existing file"** (or
   "Add file > Upload files").
4. Drag in the *entire unzipped `BassHaptics` folder contents* (all files
   and folders, including the hidden `.github` folder — if your file
   browser hides it, see the note below) and commit.
5. Go to the **Actions** tab of your repo. A workflow run should start
   automatically (or click **Run workflow** if it doesn't).
6. Wait 3–5 minutes for it to finish (green checkmark).
7. Click into the completed run, scroll to **Artifacts**, and download
   `BassHaptics-debug-apk` — it's a zip containing `app-debug.apk`.
8. Transfer that APK to your phone (email it to yourself, upload to Drive,
   whatever's easiest) and open it to install. You'll need to allow
   **"Install unknown apps"** for whichever app you use to open it
   (Settings prompts you automatically the first time).

**Note on the hidden `.github` folder**: some file managers/browsers hide
folders starting with a dot. If drag-and-drop from your OS file browser
doesn't show it, use GitHub's upload page directly (it shows all files) or,
if you're comfortable with it, use `git` from a command line instead:

```
git init
git add .
git commit -m "Initial commit"
git branch -M main
git remote add origin https://github.com/YOUR-USERNAME/bass-haptics.git
git push -u origin main
```

Every time you push new commits, this workflow re-runs and produces a fresh
APK automatically — no local Android Studio required at any point.

## Important note on this build

This project was written as complete, real Kotlin/Gradle source — not
pseudocode — but it has **not been compiled or run** in this environment
(no Android SDK/device available here). Review it in Android Studio, fix any
small build issues Gradle flags (dependency versions drift over time), and
test on your actual device before relying on it.
