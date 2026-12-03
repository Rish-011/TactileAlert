# TactileAlert

A native, offline Android assistive app written in Kotlin, Jetpack Compose and Material 3. **Not a certified safety device.** There is no website, JavaScript runtime, server, analytics SDK or INTERNET permission in this Android project.

## Download

The complete source and bundled offline models are available here. Build the APK using the commands below. The prebuilt APK is not attached to the release because its upload was interrupted; [release notes and checksum](https://github.com/Rish-011/TactileAlert/releases/latest) are available. Build caches, local SDK settings, historical APKs and raw device logs are excluded from source control. References to `artifacts/` in the development reports describe local verification outputs.

## Build and install

- JDK 21, Android SDK platform 36 and build-tools 36.0.0.
- Pinned Gradle 8.14.3 wrapper, Android Gradle Plugin 8.13.0, Kotlin 2.1.20 and KSP 2.1.20-2.0.1.
- minSdk 30 (Android 11); compileSdk/targetSdk 36.
- Point `local.properties` at your SDK (`sdk.dir=/absolute/path/to/Android/Sdk`) or set `ANDROID_HOME`. The supplied local path is machine-specific and ignored by Git.

```sh
./gradlew assembleDebug
./gradlew test
./gradlew lint
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The first developer build downloads pinned Maven dependencies. Installed APKs need no internet connection. SMS requires cellular service; the app never opens the generated Maps link itself. Quick replies are handed to the original notification app only after review and confirmation.

Open the repository in Android Studio. No Hilt is used; `AppContainer` owns the services and repositories. Install APKs from `artifacts/`; the final APK is also produced at `app/build/outputs/apk/debug/app-debug.apk`.

`./verify-milestone.sh M1` (through `M5`) runs all three required gates in sequence and copies an APK **only if they succeed**. Gate logs and APK SHA-256 values are in `artifacts/verification`. Milestone APKs capture cumulative development states; use `app-debug.apk` for evaluation.

See `RELEASE_REPORT.md` for the delivery summary, `PERMISSIONS.md` for the exact manifest inventory, and `TESTING.md` for the S24 acceptance matrix. Text entry uses a native Android editor inside Compose so its accessible hint stays separate from the editable value, including when partly scrolled out of view.

## Setup

1. Follow the seven-step helper setup. All apps are denied initially. Listening is off.
2. Allow notification access. On sideloaded Android 13+, open App info → three-dot menu → Allow restricted settings first if needed.
3. Review Samsung battery guidance in Health. Test notification intensity and DND settings.
4. Calibrate, choose allowed apps/exact sender names and signatures, and turn on listening.
5. Run the notification self-test and physically confirm the pattern. A software PASS does not prove motor movement.
6. Optional features request permissions in their own screens. Sound listening, history and volume replay are off by default. Configure SOS with a consenting test contact before relying on it.

## Implemented pipeline

`NotificationListenerService → normalizer → deny-by-default rules / source rate limit → content extractor → priority → encoder → deduplicating/preemptive queue → Vibrator waveform → optional encrypted metadata history`.

`core/` is pure Kotlin/JVM with no Android imports: Grade 1 English braille tables, Morse, count code, custom patterns, calibration logic, theme contrast tokens, extraction/rules and the priority queue. `app/` contains Android playback, Room/KSP, DataStore/Flow, WorkManager, notification actions, AlarmManager, SMS/location, foreground audio inference, accessibility key filtering and the Compose navigation/UI.

### Haptic conventions

- Every waveform begins with an explicit zero-duration, zero-amplitude delay. `Segment(0, duration, 0)` represents silent time; absent braille dots are not squeezed out.
- Serial braille has a long marker and six fixed short slots; columns have three pulse-width-coded rows. A number sign appears once before each digit run. Unsupported characters are silently skipped. Capital signs are supported by the translator; normal delivery defaults to lowercase.
- Morse uses its standard 1/3/7 timing. Count code uses 600 ms digit gaps and 1200 ms group gaps. A custom pattern is a fixed named rhythm, not a substitute alphabet.
- Pulses are at least 40 ms; the lightweight UI tick is intentionally shorter. Amplitude is scaled only when the vibrator supports it. Normal alerts use notification attributes; urgent alerts use alarm attributes.
- The OS receives one full waveform per alert. Coroutine timing only schedules whole alerts, never individual pulses. A bounded wake lock keeps the next queued alert scheduled while the screen is off.
- Urgent alerts cancel lower-priority playback, wait the configured inter-alert silence (250 ms by default), then play. Optional resume restarts the interrupted item from its beginning. The last 20 played segment lists are held in memory only.

### Data and optional features

- Training hides the answer until response, adjusts speed from actual results, and persists per-item attempts/correct counts in Room.
- History is OFF by default and saves AES-GCM encrypted package/category/time only. Android Keystore holds the key. Clear and import operations require confirmation; Android backups and transfer are excluded.
- Daily local-time reminders use exact alarm-clock scheduling and an escalating haptic foreground service. Replay acknowledges an active reminder.
- YAMNet is bundled, CPU-only and offline. See `MODEL_PROVENANCE.md` for its source, hash and correct input window. No microphone audio is saved.
- SOS sends configured SMS only after a deliberate confirmation; callbacks distinguish success from failure. The tile and launcher shortcut open the same confirmation flow. No SMS was sent to a real phone during development.
- Optional double-Volume-Down replay reads no screen content and is OFF by default. Review possible conflicts with TalkBack before enabling it.

## Verification and release limits

See `TESTING.md` for the manual S24 matrix, `KNOWN_LIMITATIONS.md` for disabled features and OS restrictions, `PERMISSIONS.md` for the exact manifest inventory, and `TRANSLATION_GUIDE.md` for the deliberately incomplete Hindi/Telugu scaffolds.

The offline Gradle gate scans merged manifests (including dependencies) and fails `assembleDebug`, debug unit tests and lint if INTERNET is present. JVM tests cover encoding, queue behavior, calibration, extraction and contrast. Instrumented tests use AndroidX accessibility checks, exercise real notification intake, run bundled-model inference, and check Keystore encryption and settings validation. Physical vibration, S24 power policies, actual SMS delivery and physical braille display operation must still be verified by the user.

## References and notices

- [Android waveform API](https://developer.android.com/reference/android/os/VibrationEffect)
- [Notification listeners](https://developer.android.com/reference/android/service/notification/NotificationListenerService)
- [Exact alarms](https://developer.android.com/develop/background-work/services/alarms)
- [Foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [Compose accessibility testing](https://developer.android.com/develop/ui/compose/accessibility/testing)
- [YAMNet](https://www.tensorflow.org/hub/tutorials/yamnet)
- [LiteRT Android](https://developers.google.com/edge/litert/android)

Third-party components: Kotlin/kotlinx.coroutines (JetBrains), AndroidX/Material (Android Open Source Project/Google), LiteRT/TensorFlow and YAMNet (Google/TensorFlow), Apache License 2.0. JUnit 4 is test-only and uses EPL 1.0. Third-party copyright remains with its owners. No app publication or production signing was performed.


## v1.1: quicker start, optional local AI, live conversion

Install `artifacts/app-debug-v1.1.apk` (also copied to `artifacts/app-debug.apk`). Existing rule/history data migrates from Room version 2 to 3; all existing rules keep automatic summarization OFF.

- Settings → Pause between alerts: default 250 ms, configurable 150–1,500 ms. Unit still controls the speed of individual pulses.
- Alerts → choose an app/contact → Automatically summarize long messages → Save. This enables real bundled MiniLM inference for long English text. The identity alert starts first; selected content follows. The toggle is also available in the live view and applies to future notifications.
- Home → Live message conversion. While Home is open, a newly accepted notification opens this screen. It displays original text, selected excerpt, exact encoder input, braille/Morse breakdown, signature/body segment timing and delivery/preparation/playback measurements. Other setup/confirmation screens are not interrupted.
- To avoid hearing/feeling two notification patterns, turn off vibration for the relevant WhatsApp notification channel in Android Settings; keep the notification channel enabled so the listener can receive it.

The model is extractive: it chooses original wording rather than inventing a paraphrase. It is opt-in, may omit details, and never replaces OTP/call/alarm handling. See MODEL_PROVENANCE.md and KNOWN_LIMITATIONS.md.
