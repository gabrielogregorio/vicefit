# Design notes

Choices that were tested on a real watch (Galaxy Watch 7, Wear OS 5, 480×480) and should only be reopened with new evidence.

## Counting

- **Manual count for push-up, bridge and overhead triceps extension** (target + Done). On push-ups and bridges the watch on the wrist does not follow the movement (the hand stays on the floor, the hips move). On the triceps extension the real signal gave 0 to 3 reps per set, so it stays manual by choice, not as a forgotten bug.
- **Removed: stride-counted running in place and imaginary jump rope.** Neither gave a reliable count. Goal ids that no longer exist are dropped when the app opens, otherwise the daily mission could never close.
- **The gold counts are ground truth.** The sets in `app/src/test/resources/gold/` were checked against the actual reps done; what the watch counted live is the expected value.
- **8 s countdown before every sensor set.** The first seconds are for getting into position (ticks), the last 3 are "hold still" (beeps); the sensor starts 2.6 s before GO and that window calibrates the resting pose.
- **Jumps count the flight, not the impact.** Take-off and landing are two similar peaks and the impact detector counted two per jump; free fall is one clean event per jump.
- **One rep at a time.** A still arm disarms the trigger and, after a few reps, the minimum interval follows 40% of the median of the last intervals (never below the exercise base). This is what fixed the row being counted twice with a pause at the top.

## App

- **The name uses the system text input** (RemoteInput intent: keyboard, voice or handwriting). A custom text field on Wear OS was buggy: the typed text only showed in the keyboard suggestion strip.
- **Focus training joined the goals once** (`focus_in_goals` flag). Unchecking a focus exercise later is respected.
- **Focus rest is fixed at 30 s**: it tires the mind, not the muscle.
- **Two sets, always.** The level makes a set harder (reps, seconds, variation, load) and never adds a third one: three sets made the daily mission too long to keep up every day. The sun timer is the only single block.
- **Injury mode counts the exercise as done instead of hiding it.** The goals stay as they are, the streak survives the injury and nothing has to be reconfigured when it heals. The mission still needs one exercise really done, so a day with everything covered does not level up by itself. The limb tags (`Injury.arms`, `Injury.legs`) are per exercise, not per stage.
- **Resistance band exercises are counted by hand.** The elastic pulls the wrist differently from a dumbbell, so the thresholds tuned on the weighted versions do not carry over, and every sensor exercise must have a real recording behind it (`GoldTest`). Until there are recordings with the tube and the flat band, they use target + Done.
- **A track with no goals is hidden from Fitness**, so the list only shows what is being trained. Goals keeps listing every exercise, which is the way to bring a track back.
- **The grippers are counted by hand.** The watch sits on the wrist and does not see the fingers closing; the screen shows the hand, the hand of the set and the finger to press instead.
- **Vibration is a one-shot at full amplitude**, not the system click effect, which was too weak to feel in the middle of a rep.
- **Language is applied by recreating the activity.** `I18n.current` is a plain value read while composing; changing it saves the choice and calls `recreate()`, which keeps the navigation back stack. The app does not depend on AppCompat's per-app locales, so it works from API 30; on Android 13+ the system per-app language (declared in `res/xml/locales_config.xml`) is what Auto follows.
- **UI texts live in the code, not in `strings.xml`.** Each text is `tr(pt, en, es)` next to where it is used and the catalog keeps its three languages per stage. Missing a language does not compile, the JVM tests can check every text, and the exercise data stays in one place.
- **Gradle hands Robolectric its Android runtime jars.** Left alone, Robolectric downloads them itself when the first screen test starts, and on the CI runners that download failed now and then and took all 14 screen tests with it. The jars are a normal Gradle dependency copied to `app/build/robolectric-runtime`, and the tests run with `robolectric.offline=true`. Bumping Robolectric means bumping the two jar versions next to it in `app/build.gradle.kts`.
- **Profile and progress take `SharedPreferences`** instead of a `Context`, so the rules run in JVM tests with an in-memory implementation (`FakePrefs`).

## Ideas not built yet

From the GTA-style mission brainstorm: wanted stars during the rest (the longer you rest, the more stars), a mission timer with AMRAP/EMOM modes, medals per mission, SMS from a fictional contact with the day's mission, a radio station as a metronome, and do-not-disturb while training.

Open points: the crown/bezel on the adjust screens was not tested on the real watch, and the gold set for steady aim only catches a regression by a small margin (tightening the tolerance from 7° to 4° drops the matching samples to 98%, just under the 99% gate).
