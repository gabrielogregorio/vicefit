# vicefit

A Wear OS workout app styled after the in-game phone of GTA VI: a home screen with a wallpaper, a reminders card and round app icons; a Fitness app with graphite cards and level rings; a Status screen and MISSION PASSED in the style of the pause menu; WASTED when you break your streak. Vice City vibes, synthwave sounds, neon stick figure.

The watch counts your reps with its own motion sensors, levels you up one step per day of completed mission and speaks Portuguese, English and Spanish.

<p align="center">
  <img src="docs/media/cover.gif" width="720" alt="A figure taps the watch and presses a 20 kg barbell while the watch counts each rep, then twelve exercises are completed and MISSION PASSED shows up">
</p>

<p align="center">
  <img src="docs/media/tour.gif" width="240" alt="Home, Fitness and an exercise">
  <img src="docs/media/sensor-squat.gif" width="240" alt="Squat counted by the sensor">
  <img src="docs/media/focus-aim.gif" width="240" alt="Steady aim focus training">
</p>
<p align="center">
  <img src="docs/media/languages.gif" width="240" alt="Language setting">
  <img src="docs/media/status.gif" width="240" alt="Status menu">
  <img src="docs/media/mission-passed.gif" width="240" alt="Mission passed">
</p>

The cover is drawn by `tools/cover.py` around real watch screenshots. The six GIFs below it are recorded on the Wear OS emulator by `tools/demo.py`; the reps and the shaking crosshair come from a synthetic movement fed to the emulator accelerometer, not from an edited video.

## What it does

- **Daily mission**: pick the exercises you want as goals (★). Finishing every goal on a new day is +1 level (at most one per day). Training on consecutive days builds a streak; skipping a day shows WASTED and resets the streak, but **the level stays**.
- **Gets harder slowly**: 2 sets per exercise at every level, rest drops from 75 s to 30 s, reps and seconds grow up to a cap, and some exercises switch variation (incline push-up → knee push-up at level 9 → full push-up at 18; bodyweight squat → goblet 8 kg at 10 → 2×8 kg at 22).
- **61 exercises in 11 tracks**: Strength, Cardio, Core, 20 kg barbell, Running in place, Focus, Light burn (low impact, no jumping), Mixed (floor and standing leg raises and a 10-minute sun timer), Flexibility (held stretches), Handgrip (finger gripper, all four fingers or one at a time, and an adjustable gripper held closed: one hand per set, the screen shows the hand and lights the finger to press, the hold grows up to 20 s and then the load goes up 5 kg) and Resistance bands (lateral raise, squat, shrug and upright row standing on the tube with handles; pull-apart, standing press, seated row, biceps curl and seated knee opening with the flat band: all standing or seated, counted by hand, and the figure shows where the elastic runs). Equipment: two 8 kg dumbbells, a 20 kg barbell, the two grippers, a resistance tube, a flat band and your body.
- **Only your tracks on screen**: Fitness lists a track only while at least one of its exercises is a goal. Uncheck every exercise of a track in Goals (say, the three Handgrip ones) and the track disappears; check one again and it comes back. Inside a track only the goals are listed and counted, so an exercise unchecked in Goals leaves its track as well. Goals always lists every exercise, each with its animated figure as a preview (only the rows on screen animate).
- **Reps counted by the sensor** for 16 exercises, by hand (target + Done) for push-up, bridge, overhead triceps extension, side bend, the grippers and the resistance band exercises, by time for planks, jumping jacks and the like. The sun timer is a single 10-minute block; everything else is 2 sets.
- **Feedback on the wrist**: every counted rep, set start and focus event is a 120 ms pulse at full motor power; the end of a set, a rest or the mission is three full-power pulses.
- **Focus training**: steady aim, one-leg balance, reflex with decoys, box breathing and breath hold.
- **Injury mode**: Settings → Injuries marks a hurt arm or leg (left or right). Every exercise that loads a marked limb counts as done for the daily mission until the mark is cleared, and the ones where each side works alone (dumbbell curl, row, press, lateral raise, side-lying leg raise, hip flexor stretch) tell you to train the healthy side only. They can still be opened and done.
- **Data survives updates and moves**: a text backup of level, goals, records, profile and history can be exported and restored with adb (see [Backup](#backup)), and data saved by version 1.0 is converted on first start.
- **Settings and profile**: name (system text input: keyboard, voice or handwriting), language, weight, height, age and sex, live BMI with the WHO class, estimated body fat (Deurenberg 1991) and a progress screen with the weight chart and a local history of every change.

## How the counting works

`RepCounter` gets the accelerometer plus the fused gravity vector at ~50 Hz and has no Android dependency, so it runs the same on the watch and in JVM tests.

- **Vertical** (squat, row, press, deadlift...): the linear acceleration projected on gravity, band-passed. Each rep is a downward phase followed by a positive lobe above an adaptive threshold.
- **Angle** (curl, lateral raise, swing, crunch): the gravity angle relative to the recent lowest point. Rising `high` degrees and coming back `high - low` is one rep, so a slowly drifting rest position doesn't block counting.
- **Jump**: counts the free-fall flight (vertical acceleration near −g for at least 0.22 s), not the take-off and landing peaks, which used to count double.

One rep at a time: every count needs the whole cycle, a still arm disarms the trigger, and after a few reps the lock between reps follows your pace, so a row with a pause at the top is not counted twice. The 8 s countdown before each set lets you get into position; the last 2.6 s calibrate the resting pose.

Every set is saved as CSV (`Android/data/app.vicefit/files/sensors/`) with the raw sensors, the signal and the live count, which is how the thresholds were tuned with real movement.

## Focus training

- **Steady aim** and **balance**: the reference is the pose at the end of the countdown. Time only counts while the deviation (gravity angle) and the tremor stay inside the limits; the crosshair tightens every level. Both also save CSV (signal = deviation in degrees).
- **Reflex**: a target appears at a random time and the reaction is measured from the frame it was drawn to the finger touching the screen. Tapping early is a false start; from level 8 red decoys show up. Keeps the best average.
- **Box breathing**: 4 phases guided by a ring and vibration, 4 s each (5 s at level 10, 6 s at 20).
- **Breath hold**: three guided breaths, then hold and tap when you let go; when you reach the goal the app tells you to breathe. Keeps the record.

## Languages

Portuguese (Brazil), English and Spanish. Settings → Language cycles through **Auto**, Português, English and Español; Auto follows the system language (and the per-app language from the system settings on Android 13+), with English for any other language. Every UI text goes through `tr(pt, en, es)` / `t(pt, en, es)` in the code, so a missing translation is a compile error, and `I18nTest` checks that none of them is empty or an untranslated copy. Numbers use the decimal separator of the language and dates follow its order.

## Install on the watch

```bash
# on the watch: Settings > Developer options > ADB debugging + Wireless debugging
adb pair    <IP>:<PAIRING_PORT>   # code shown on the watch
adb connect <IP>:<CONNECT_PORT>
adb install -r vicefit.apk
```

The APK comes from the [releases](../../releases) or from the build below. Ports change every time wireless debugging is turned on; to find the advertised ones: `avahi-browse -rtp _adb-tls-connect._tcp` (connect) and `_adb-tls-pairing._tcp` (pairing). The watch Wi-Fi sleeps with the screen off, so keep it on while using adb. Installing with `-r` keeps level, goals, profile and history.

## Backup

Everything the app saves fits in one text file, one value per line. To move the data to another install (or keep a copy):

```bash
adb shell am start -n app.vicefit/.MainActivity --ez export true                       # writes backup.txt
adb pull /sdcard/Android/data/app.vicefit/files/backup.txt                             # copy it out
adb push backup.txt /sdcard/Android/data/<other id>/files/restore.txt                  # drop it in the other install
```

The other install restores `restore.txt` the next time it opens (once per file). Updating with `adb install -r` keeps the data without any of this.

## Build

Requirements: Android SDK (compileSdk 36, via `ANDROID_HOME` or `local.properties` with `sdk.dir`) and an installed JDK 17. The Gradle daemon finds the JDK by itself (`gradle/gradle-daemon-jvm.properties`); if it doesn't, `./gradlew --stop` and export `JAVA_HOME` pointing to a JDK 17.

```bash
./gradlew assembleRelease            # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest          # every test below, on the JVM
./gradlew lintDebug                  # Android lint (errors fail)
python3 tools/generate_sounds.py     # regenerates the sounds (synthesized, no third-party samples)
```

Without a release keystore the APK is signed with the local debug key (see [CI/CD](#cicd) for real signing).

Open the app directly on a screen (tests, screenshots, demos), optionally forcing a language:

```bash
adb shell am start -n app.vicefit/.MainActivity --es screen exercise/row --es lang es
# screens: home, fitness, category/STRENGTH, exercise/<id>, goals, status, settings, adjust/weight, history, mission, wasted
```

Emulator: AVD `Wear_OS_Large_Round` **with `-gpu host`**. With `swiftshader_indirect` the 36.5 emulator crashes when the workout screen opens (an emulator bug, not the app's).

## Tests

All of them run on the JVM, without a watch or emulator (`./gradlew testDebugUnitTest`):

| Test | What it covers |
| --- | --- |
| `RepCounterTest` | Synthetic 50 Hz signals: squats at three speeds, curls, partial curls that must not count, rows with pauses, jumps, a still arm |
| `GoldTest` | 57 real rep sets and 5 real focus sets recorded on the watch with the approved version must give exactly the count the watch gave live |
| `FocusTest` | Stability (still aim inside, dropping arm and strong shake outside, balance sway), box breathing phases, reflex decoys, tolerances per level |
| `I18nTest` | Auto language resolution, manual choice, menu cycle, every catalog and `tr()` text filled and translated, number formats |
| `ProgressTest` | Mission closes only with every goal, one level per day, a skipped day resets the streak but keeps the level, records, name, saved language, tracks without goals hidden |
| `CatalogTest` | Unique ids, targets grow and respect the cap, no exercise over 2 sets, the low-effort tracks use no sensor or equipment, gripper hold grows in time and then in load, hands alternate per set, the elastic track is standing or seated and hand-counted |
| `InjuryTest` | Which exercises an injured limb covers, one-sided exercises keep the healthy side, covered goals count as done without blocking the mission, clearing the mark brings them back |
| `BackupTest` | Export and restore round trip, conversion of the data saved by version 1.0 |
| `ProfileTest` | BMI and WHO classes in the three languages, Deurenberg body fat, history round trip, saved profile and history |
| `ScreensTest` | Robolectric + Compose: home, Fitness, category, exercise, status, mission passed, WASTED, settings (language row), injuries, adjust and history render in Portuguese, English and Spanish |
| `RealReplayTest` | Not a gate: runs the sets pulled into `real-sensors/` (out of git) through the current counter and writes `app/build/real-replay.csv` |

### Gold data

`app/src/test/resources/gold/` holds the real sets as gzipped CSV, named `date-time-<exercise>-s<set>-r<count>.csv.gz` (focus sets also carry `-n<level>`, because the tolerance depends on it). `-rN` is what the watch counted live. If a change to `RepCounter` or to `Catalog.detections` breaks `GoldTest`, it is a regression; if the change is on purpose, record new sets on the watch and replace the gold. Every sensor-counted exercise must have at least one gold set (`GoldTest` checks it). These files are binary fixtures, collapsed in GitHub diffs by `.gitattributes`.

## CI/CD

GitHub Actions, in `.github/workflows/`:

- **`tests.yml`**, on every pull request and push to the main branch: `tests` (all the unit and screen tests), `lint` (Android lint, errors fail) and, when both pass, `apk` (release APK as a build artifact, to try a PR on the watch). Mark `tests` and `lint` as required checks in the branch protection.
- **`release.yml`**, on a `v*` tag (or by hand for an existing tag): checks that the tag matches `versionName`, runs tests and lint again, builds and signs the APK and publishes it with its SHA-256 on a GitHub release.

Release signing uses four repository secrets: `VICEFIT_KEYSTORE_BASE64` (`base64 -w0 vicefit.jks`), `VICEFIT_KEYSTORE_PASSWORD`, `VICEFIT_KEY_ALIAS` and `VICEFIT_KEY_PASSWORD`. Without them the release is signed with a throwaway debug key and says so: it installs, but it cannot update an install signed with another key. Actions are pinned by commit SHA and the Gradle wrapper is validated on every run.

Releasing: bump `versionCode` and `versionName` in `app/build.gradle.kts`, merge, then `git tag v1.1.0 && git push origin v1.1.0`.

## Demo tools

- `tools/demo.py [scenario ...]`: records the README GIFs on a running emulator (scenarios: `tour`, `sensor-squat`, `focus-aim`, `languages`, `status`, `mission-passed`, `wasted`). It finds buttons by their text through uiautomator, feeds synthetic movement to the accelerometer through the emulator console and records through the console too (the device's `screenrecord` drops the end of animations).
- `tools/cover.py [--capture <ip:port>] [--out docs/media/cover.gif]`: draws the cover GIF at the top of this page. The figures come from the poses in `Figure.kt` and the names and colors from the catalog, so the cover follows the app; the watch screens in it (the rep count and MISSION PASSED) are real screenshots that `--capture` grabs from a watch over adb, into `demo-out/cover/`. Needs Pillow and ffmpeg.
- `tools/screenshots.sh <dir> [lang]`: installs the APK and takes a screenshot of every screen.

## Project layout

- `Exercises.kt`: catalog (61 exercises, stages per level, tips in three languages), progression and the sensor detection per exercise
- `RepCounter.kt` / `RepSensor.kt`: rep counter (pure Kotlin) and the sensor wiring + CSV recording
- `Focus.kt` / `FocusScreens.kt`: focus rules, `Stability`, and the aim, balance, reflex, breathing and breath hold screens
- `Progress.kt`: level, streak, goals, records, name and language choice (SharedPreferences)
- `Profile.kt` / `SettingsScreens.kt`: profile, BMI, history and the settings, adjust, injuries and progress screens
- `Injury.kt`: injury mode (which exercises load arms or legs, and which can be done one-sided)
- `Backup.kt`: text backup, restore and the conversion of version 1.0 data
- `Language.kt`: languages, `tr()`, automatic resolution
- `Screens.kt` / `Theme.kt` / `Figure.kt`: screens, the GTA-style visual kit, the animated neon figure and the hand figure of the grippers
- `Sfx.kt` + `res/raw/*.wav`: sounds and vibration

More on the design choices in [docs/design-notes.md](docs/design-notes.md).
