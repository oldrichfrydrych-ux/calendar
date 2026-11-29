# Do-day — rules for Claude Code

Olda's personal Android calendar, the companion of his task app (`oldrichfrydrych-ux/task-app`). He is new to Android development: you write most of the code, he steers and tests on his phone.

## Before any work
- Read `docs/design.md` (the spec) and the current plan in `docs/superpowers/plans/`.
- Work through the plan task by task, in order. Don't start a later phase's work early.

## Fixed choices
- Kotlin, Jetpack Compose, Material 3 from the stable Compose BOM, Gradle Kotlin DSL, one `app` module — plus `:baselineprofile`, a test-only module whose single job is generating the baseline profile. Olda bent the one-module rule for it on 29 November. Nothing of it ships in the APK and nothing else may join it: no design-system module, no build-logic, no convention plugins.
- App id and package `cz.olda.doday`, app name "Do-day", minimum SDK 29.
- Look: Option 2 "Soft" from `docs/design.md` → Look. Nunito, bundled. No dynamic colour.
- Code identifiers in English; user-facing text only in `res/values/strings.xml` (Czech).
- Keep the core ready for Windows: no `android.*` imports or `Context` in domain logic (free time, goal counting, the quick-add parser). Android-only work (calendar storage, notifications, the widget) sits behind small interfaces in its own files.
- The Inbox lives in the task app. Until it shares its data, code against the `InboxSource` interface with a local stand-in.
- Keep `LICENSE` and the credit to Expressive Calendar (MIT).

## Motion
- All motion follows `docs/design.md` → Motion and uses the springs in `ui/motion/Motion.kt` (Quick, Move, Playful). No hand-picked durations elsewhere.
- Animations are interruptible. Never block input, saving or navigation on an animation finishing.
- Animate position, scale and alpha through `graphicsLayer` or lambda modifiers.
- Judge smoothness in a release build (`./gradlew installRelease`), never in debug.
- The app must work with Android's "Remove animations" on (animator duration scale 0).

## How to work
- Test first: write the failing test, run it, implement, run again.
- Commands (Windows: `gradlew.bat` instead of `./gradlew`):
  - unit tests: `./gradlew testDebugUnitTest`
  - device tests (phone connected): `./gradlew connectedDebugAndroidTest` — the test runner holds the screen on for the whole run, because a phone that sleeps or dozes part way through fails nearly every test after it with "no compose hierarchies found". A PIN on the lock screen still needs unlocking by hand. Don't hold the screen on yourself with `adb shell svc power stayon true`: it fights the runner's own screen handling and produces that same error in a handful of tests per run, scattered differently each time.
  - install on the phone: `./gradlew installDebug`
  - smoothness check: `./gradlew installRelease` (signed with the debug key when there is no `keystore.properties`)
- Small files with one job each. Keep the codebase easy to follow.
- Ask Olda before adding any new library or permission. Libraries already named in `docs/design.md` (Navigation Compose, Nunito) count as approved.
- Commit at the end of each task with a clear message, then push.
- Never commit `local.properties`, `keystore.properties`, keystores or API keys.

## Talking to Olda
- After each task, explain in plain language what changed and what he should check on his phone, including how the animation should feel.
- If something needs his hands (a setting on the phone, an account, a click in Android Studio), say exactly what to do.
