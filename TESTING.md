# Testing

Run `./gradlew assembleDebug`, `./gradlew test`, `./gradlew lint` at every milestone. Real hardware tactile and assistive technology tests are required; emulator success is not evidence of perceivable vibrations.

## M1 physical checks

1. Install M1 on S24 and hold it in the user's usual position. In Playground enter `4821`. Try braille serial, columns, Morse and count; the count sequence must be 4/8/2/1, and each braille sequence must start with the number sign. Custom is an explicitly fixed named pattern.
2. Compare `a`, `b`, `ok`, `SOS` and `0 12`. Confirm silence in absent-dot slots, long/short discrimination, and distinguish all eight signatures later in identity setup.
3. Run calibration without a helper revealing trial answers. Complete three trials at each long/short ratio. Accept the recommendation, force-stop/reopen, and verify persistence. Override speed and intensity if needed.
4. Switch dark/light/system. Change OS theme while using system mode. Set font scale to 200% and largest display size; every control must remain scrollable and readable in portrait and landscape.
5. Enable actual TalkBack and a physical braille display. Read the screen title, all controls and toggle states. Verify reading order, Back, typed text, and button activation. Automated checks do not replace this.
6. Repeat with Samsung vibration intensity low/off/high and DND on/off. Do not assume a submitted waveform is physically delivered.

## Evidence policy

Only report a milestone built when its assembleDebug, test and lint commands succeed. Store command logs under `artifacts/verification`. A device check remains NOT RUN until performed; do not infer physical accessibility, SMS delivery or sound recognition from a JVM or emulator test.

## Full S24 acceptance matrix — all rows require physical verification

Record device model, One UI version, Android version, build number, font/display size, vibrator capabilities and app version. Use the final APK. Every row below is **NOT RUN on S24** until a tester records a result.

| Area | Procedure | Expected / evidence to record |
|---|---|---|
| Install and migration | Clean install; separately upgrade M2/M3/M4 to final without uninstalling | Setup works; rules, training and history survive the Room migration; no INTERNET permission |
| Restricted settings | Sideload with the intended installer; try notification access | App-info guidance works or accurately explains installer restrictions; repeat for optional accessibility and SMS |
| Default deny | Post WhatsApp/SMS/bank notifications before allowing apps | No content alert before allow-list setup and listening ON |
| Intake and sender matching | Allow one app and one exact sender; send actual messages and incoming calls | Right signature, content mode and source; disallowed senders remain silent |
| OTP and amounts | Use non-sensitive test OTPs, delivery codes, INR/₹/Rs. notifications | Correct digits; number sign once per run; no claim of hidden/redacted OTP recovery |
| Noise and queue | Generate summaries, ongoing progress, duplicate posts, LOW burst and urgent call | Noise ignored; dedupe 20 s; one digest; cap 20; urgent preemption and 1.5 s silence; optional restart |
| Screen off | Lock screen, wait 10 minutes, receive notifications | Whole waveforms and following queued alert delivered; record delays or suppression |
| Samsung power policy | Battery optimized/unoptimized; Never auto sleeping apps; force-stop and reopen | Health guidance is honest; document force-stop and OEM limitations |
| DND and intensity | DND off, priority-only, total silence; Samsung intensity off/low/high | Readable settings or explicit unreadable state; physically check suppression rather than trusting PASS |
| Self-test | Run manually; revoke post/listener permission; restore; observe a daily run | Real notification reaches playback when enabled; failure message and fault pattern when possible; double tick after new grants |
| Calibration | Complete staircase and all ratio/gap/intensity trials without being told the answer | Recommendation matches recorded performance; accepted values persist; rotation retains trial state |
| Encodings | Feel a, b, ok, SOS, 4821, 0 12 and punctuation in each applicable encoding | Distinct patterns; unsupported chars skipped; custom remains a named fixed pattern |
| Training | Answer correctly/wrongly; switch encoding and category; restart app | No answer before response; 5 correct speeds up, 2 wrong slows down; real item counters persist |
| Themes and layout | Dark, light, system with OS switch; portrait/landscape; 200% font and largest display | All controls readable, scrollable and usable, including navigation; no overlap/clipped labels |
| TalkBack | Enable the actual service; navigate all screens, confirmations, forms, keypad and grid | Titles announced, usable focus order/heading, meaningful button names/toggle states, no traps; verify actual focus movement |
| Braille display | Pair the user's physical display and use all daily tasks | Correct labels, cursor/focus routing, answer entry, confirmation and replay; log hardware/firmware |
| History | Enable, receive alerts, restart; inspect app DB on a test device; clear with Cancel/Confirm | Only encrypted metadata; no message/OTP/audio; Cancel preserves entries, Confirm clears |
| Replies | Test a supporting messaging app, an unsupported app, expired notification and locked phone | Preset reviewed before send; unsupported/failed states explicit; recipient confirms actual delivery |
| Reminders | Set next-minute daily alarm, lock, acknowledge via Home and replay | Escalation until acknowledge; exact access denial handled; remove confirmation works |
| Reboot/time zone | Reboot with reminder and sound enabled; unlock; change time zone | Reminders rescheduled; sound remains OFF with resume notice; no background microphone start |
| SOS preparation | Configure a consenting test contact using picker; deny/revoke SMS/location separately | No READ_CONTACTS/READ_SMS/READ_PHONE_STATE needed; validation and denial paths clear |
| SOS test only | Home/tile/shortcut; Cancel; let 10 s expire; then send to a test number | Only deliberate confirmation sends; message exactly matches review; recent location or explicit no-location; sent/failure rhythm distinct |
| SMS failures | No SIM, radio off, no service, insufficient balance, dual-SIM default missing | Honest error/partial-send state; no automatic retry; recipient delivery never claimed from a sent callback |
| Sound detection | Start from UI; real doorbell/knock/alarm recording/baby cry/dog/siren at safe levels | Real event labels, adjustable thresholds, 15 s cooldown; measure both misses and false positives |
| Sound battery | Quiet room and busy room, screen off for 24 h | Record mAh/% drain, temperature, inference failures and false alarms; no assumed accuracy |
| Volume replay | OFF by default; enable disclosure/system service; double press unlocked/locked with TalkBack on/off | Replays/acknowledges where supported; single press remains volume; disable on conflict |
| Files | Export to device storage; import valid and malformed/out-of-range JSON | Correct round trip; Cancel/invalid input changes nothing; no permissions or listening enabled by import |
| Privacy | Airplane mode except a deliberate cellular SMS test; inspect merged manifest and local storage | No internet permission, no audio/content logs/files; only user-confirmed SMS/reply handoff |

## Automated execution

```sh
./gradlew assembleDebug test lint
./gradlew connectedDebugAndroidTest
```

Instrumented accessibility checks require API 34+; run compatibility install/smoke tests separately on API 30. The development emulator is API 36.1 (x86_64), not a Samsung device. Test SMS methods must not be exercised against real contacts by automation.

`artifacts/verification` contains milestone build/test/lint logs and selected device-test logs. Passing JVM/Compose tests cannot substitute for rows involving touch perception, a physical braille display, cellular delivery, manufacturer power management or 24-hour endurance.


## v1.1 targeted S24 checks

- Compare a new allowed WhatsApp message with the queue idle versus another alert already playing. Record the live screen's notification-to-listener and listener-to-vibrator measurements. Compare with WhatsApp channel vibration ON and OFF; keep the channel itself enabled. Record physical motor onset separately.
- Change Pause between alerts from 250 to 1,500 ms and back. Confirm first idle alert has no artificial initial pause, while queued messages retain the configured separation. Check whether the intended user can distinguish messages with the shorter pause.
- Enable automatic summaries for one allowed sender/app and save. Send a long English multi-sentence test message and confirm immediate identity pattern, a selected original sentence, exact encoded text and subsequent content vibration. Check OFF, short messages, unsupported scripts, count/custom encodings, and OTPs at the end of a long message.
- Stop playback or enable Quiet while a summary is running. Confirm no delayed content starts afterward. Disable a rule or its summary toggle while inference is pending.
- Open Home and receive an allowed message: the live view opens. While configuring SOS or calibrating, receive a message: the existing screen must not be interrupted. Background and reopen: message previews must be cleared. History must still contain encrypted metadata only.
- Upgrade an existing M5 install without clearing data. Rules and training/history survive; automatic summaries remain OFF for existing rules.
