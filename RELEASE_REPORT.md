# TactileAlert debug evaluation build

Native Kotlin / Jetpack Compose / Material 3 Android project. Android 11+ (minSdk 30), target/compile SDK 36. This is an assistive aid, not a certified safety device. Use the final APK for evaluation.

## Milestones and files

| Milestone | Scope | Artifact |
|---|---|---|
| M1 | Pure haptic encoders and queue, Android waveform player, playground, calibration | `artifacts/app-debug-M1.apk` |
| M2 | Notification intake, deny-by-default rules, Home, Health, onboarding, real notification self-test | `artifacts/app-debug-M2.apk` |
| M3 | Training, identities, encrypted metadata history, replies, reminders, settings | `artifacts/app-debug-M3.apk` |
| M4 | Bundled YAMNet, microphone foreground service, SOS/tile/shortcut, diagnostics | `artifacts/app-debug-M4.apk` |
| M5 | Optional volume replay, accessibility corrections, translation scaffolds, documentation | `artifacts/app-debug-M5.apk` |
| Final | v1.1: faster intake, local summaries, live conversion | `artifacts/app-debug.apk` |

Every milestone has successful `assembleDebug`, `test`, and `lint` logs in `artifacts/verification`. Earlier APKs preserve development snapshots, including navigation lifecycle behavior corrected in M3. All artifacts are debug signed; source builds use the developer's local debug key and may require uninstalling the supplied APK if signatures differ.

## Functionality and limits

Implemented code connects the notification-to-waveform pipeline, priority/deduplication/digest logic, all five encoding choices, calibration and blind-answer training, real Room accuracy, app/sender rules, encrypted optional history, RemoteInput replies, daily exact haptic alarms, offline sound inference, explicit SOS SMS with optional one-shot location, and opt-in volume replay. Permission denial and unavailable actions have visible states. No SMS was sent during automated verification.

Disabled and labelled: Indian-language braille pending validated liblouis integration; Grade 2; incomplete Hindi/Telugu translations; personal name recognition; count-code letter/word drills and fixed-custom-pattern text drills. Notification replies require support from the originating app. See `KNOWN_LIMITATIONS.md` for complete boundaries, including Android OTP redaction, OEM suppression, process death, calibration limits and partial SMS sending.

The exact permission list and all merged components are in `PERMISSIONS.md`; the full merged manifest is `artifacts/verification/final-merged-manifest.xml`. INTERNET, READ_CONTACTS, READ_PHONE_STATE and READ_SMS are absent. A deliberate INTERNET injection was rejected by the build gate and then removed.

## Top five S24 checks

1. Sideload and follow restricted-settings, notification access and Samsung battery setup. Allow one test sender, lock the screen, receive a real message/OTP/call and test DND/intensity changes. Physically verify the self-test pattern.
2. Calibrate with the intended user. Distinguish `4821`, letters, number signs, gaps and all eight signatures. Check urgent preemption, quiet mode and replay.
3. Use real TalkBack and the user's physical braille display through daily tasks and confirmation screens. Test 200% font, largest display size, landscape and both contrast themes.
4. Use a consenting test number for SOS via Home, tile and launcher shortcut; test Cancel, expiry, SMS/location denial, no service and partial failures. Check next-minute reminders, acknowledgement, reboot and time-zone changes.
5. Test actual sounds at safe volumes, including false positives and missed events, then measure 24-hour screen-off battery drain. Confirm reboot requires manual sound-listening resumption. Retain certified vibrating smoke alarms.

All physical S24 matrix rows remain NOT RUN until completed on hardware. Emulator checks cannot establish motor perception, cellular delivery, braille-display interoperability, Samsung power behavior or sound-detection reliability.


## v1.1 follow-up: faster delivery, local summaries, live view

User-requested update on 2026-10-15. Version code 6, version name 1.1-debug; install `artifacts/app-debug-v1.1.apk`, also copied to `artifacts/app-debug.apk`. Historical M1–M5 APKs remain available unchanged.

The intake path now uses cached settings/rules rather than issuing new storage reads per notification. The haptic player starts an idle queue synchronously and schedules only actual pending work instead of polling every 50 ms. Default inter-alert separation is 250 ms, configurable from 150 to 1,500 ms. Pulse timing/calibration is unchanged. An already-playing message, OS notification delivery or vibration arbitration can still cause a wait.

Bundled MiniLM (approximately 22 MiB) runs locally with ONNX Runtime. Per-rule automatic summarization defaults OFF. It selects original sentences for long English messages; identity vibration is queued before inference, and content follows. It is not a generative LLM. OTPs bypass summarization and remain digits; calls/alarms/count/custom are excluded. Original text remains available in the foreground live conversion screen, alongside exact encoded text, the timeline and timing measurements. Backgrounding clears previews; persistent history remains metadata-only.

Model provenance, hashes, licenses, bounds and fallback behavior are in MODEL_PROVENANCE.md. The exact permissions remain documented in PERMISSIONS.md and the final merged manifest; no INTERNET permission is added.

### Final v1.1 verification

`assembleDebug`, `test`, and `lint` passed. All 18 JVM tests and 11 Android instrumentation tests passed on an API 36.1 emulator. Tests cover real offline MiniLM inference, immediate idle intake, opt-in summary playback, OTP bypass, stopping pending summary playback, Room v2-to-v3 migration, settings round trip, notification self-test, accessibility and navigation. The live conversion screenshot was visually reviewed; evidence is in `artifacts/verification/v1.1-live-conversion.png`. APK signature and 16 KiB ZIP alignment checks passed; bundled arm64 native libraries meet 16 KiB LOAD alignment.

The final emulator sample measured **7 ms from listener intake to vibrator submission** while idle and **395 ms for cold local summarization**. These are single emulator samples, not actual WhatsApp delivery-to-motor timings or Samsung S24 performance guarantees. A queued alert, Android delivery, or another app's vibration can still delay perception. Disable WhatsApp channel vibration in system settings if only the TactileAlert pattern is wanted; keep its notifications enabled.

The universal debug APK is approximately 150 MiB, including the offline model and native runtimes for multiple architectures. No new permissions were added. The physical S24 checks above and the v1.1 matrix in TESTING.md remain to be run on hardware.
