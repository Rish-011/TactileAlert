# Known limitations and release boundaries

This is an assistive aid, **not a certified safety device**. Do not depend on it as the only way to detect smoke, fire, an emergency, a medication time, or a person asking for help. Keep certified vibrating smoke alarms and configure the phone's built-in Emergency SOS.

## Explicitly unavailable

- Indian-language braille: the `BrailleTranslator` interface exists, but the Indian translator deliberately refuses to translate. A validated liblouis integration and user testing are required. No invented dot mappings are shipped.
- Grade 2 contracted braille: out of scope. English Grade 1 is implemented.
- Hindi and Telugu interface translations: empty resource scaffolds are included. The language options are labelled unavailable. English is the supported interface.
- “Name called” recognition: disabled; YAMNet is not a personal keyword-spotting model.
- Letter/word drills with count code, and text/digit drills with a fixed custom pattern: disabled. Count code represents digits only; a custom pattern is a named rhythm, not an alphabet.
- Unsupported notification replies: visibly unavailable when the originating notification has no free-form `RemoteInput` action. App authentication or an expired PendingIntent can still prevent a reply.

## Android and Samsung constraints

- No physical Galaxy S24, SIM SMS delivery, physical braille display, or deafblind participant has been tested during development. Software checks do not establish tactile distinguishability or medical/safety suitability.
- Samsung notification vibration intensity, Do Not Disturb, sleeping apps, thermal limits, and battery optimization can scale, delay or suppress alerts. Health reports readable system values and reports missing values as unreadable. There is no supported API to determine all Samsung policy state, or to prove a waveform physically moved the motor.
- The self-test verifies that a real private notification reaches the listener and that `Vibrator.vibrate` is invoked. PASS does **not** certify physical vibration. Daily WorkManager checks are best effort, not exact-time checks; manual self-tests and daily checks can vibrate even when notification listening is off.
- Sideloaded apps can be blocked by Android restricted settings. Some installers/carriers also restrict SEND_SMS. The app cannot bypass this; use the documented system setup and verify the actual permission.
- Android 15+ may redact sensitive notification content such as OTPs from untrusted notification listeners. The app cannot recover redacted digits, hidden lock-screen content, or notification text that another app never exposes. It still plays the allowed identity signature. No notification-permission bypass is attempted.
- App discovery lists launcher-visible apps, not every hidden/system package. Contact rules match an exact notification sender string; they do not prove contact identity, and group/alias changes can stop matching.
- Playback/reply buffers and dedupe state are in memory. Process death clears them. There is no promise of locked-screen replay after process death. The listener is OS-bound and requests rebind after disconnection; Android can still stop it.
- Ordinary incoming notifications are limited to six accepted rule evaluations per source per minute. Calls and alarms are exempt. LOW bursts are condensed to one digest per 30-second digest interval. Queue capacity is 20 pending alerts; overflow can drop items. Urgent preemption observes the configured inter-alert silence (250 ms by default in v1.1) and restarts an interrupted alert from its beginning if configured.
- Volume-key replay is optional and OFF by default. It must also be enabled in system Accessibility settings. The first keypress still changes volume. TalkBack, other accessibility services, Samsung shortcuts, and lock-screen policy can prevent key filtering. Turn it off if it interferes. It requests no window content or accessibility events.
- The SOS tile and launcher shortcut open the confirmation screen; unlocking can be required. No unsupported power-button, both-volume-key, or multi-finger interception exists. SOS is the sole deliberate exception to the no-time-limited-prompts rule: confirmation expires after 10 seconds, leaves the screen open, sends nothing, and offers re-arming.

## Sound events

- A real YAMNet TFLite model and label list are bundled, with provenance/hash in `MODEL_PROVENANCE.md`. No model is fetched at runtime.
- YAMNet's raw tensor is 15,600 samples (975 ms) at 16 kHz, needed for its 960 ms analysis window. The hop is 7,680 samples (480 ms), i.e. 50% of the analysis window. Supplying only 15,360 samples would be the wrong input shape.
- Thresholds are hypotheses, not calibrated accuracy guarantees. False positives and missed sounds are expected, especially for distant alarms, background noise, overlapping sounds, phone placement, and the phone's own vibration. Each event has a 15-second cooldown. The Test buttons play signatures; they explicitly do not pretend to test recognition.
- Microphone recording is continuous only while the foreground service is running. It consumes battery; a rolling PCM buffer lives in memory and is never saved. The microphone service starts only from the foreground UI. It never automatically restarts after reboot or process death; the user must resume it.
- If app notifications are denied, Android can hide the microphone notification from the notification drawer while still listing the foreground service in its active-apps UI. Grant notifications in Health for a visible persistent notification.

## SOS, reminders, storage and calibration

- SMS uses the device's default SMS SIM and can incur charges. SIM selection, carrier balance, service, restricted permission, and carrier errors can prevent sending. “Sent” means Android returned success for all parts, not that a recipient read or received them. Partial sends are reported as failures and are never retried automatically.
- Location is one-shot, foreground-only and optional. A last-known location is used only if at most five minutes old. An unavailable, denied or stale location results in text without a Maps link; the confirmation screen says so. The reviewed message is frozen when SOS is armed, so a later location result is not silently added to a confirmed message.
- Reminders are daily local-time alarms using `setAlarmClock`, with escalation in an alarm foreground service. They are rescheduled after reboot/unlock and time/time-zone changes. Exact-alarm revocation, force-stop, uninstall, powered-off phones, or OS policy can prevent delivery. START_NOT_STICKY avoids an uncontrolled restart; a killed alarm service may stop escalation.
- History is OFF by default. Only source package, category and timestamp are encrypted with AES-GCM under Android Keystore. No sender, text, OTP, audio, or segments are stored in history. Entry IDs/counts and training/app settings remain ordinary app-private Room/DataStore data. Backups/device transfer are excluded. Losing the Keystore key makes old history unreadable; it can be cleared.
- Settings export/import covers global theme, text size, timing, encoding and the active custom pattern. It does not export permissions, identities, all named patterns, contacts, training scores or history. Use on-device storage; the system document picker may offer cloud providers. Import requires explicit confirmation and never grants permissions or enables listening.
- Calibration is an adaptive heuristic, not a clinical assessment. Trials and the recommendation are real, but a helper/user must validate the chosen parameters. Progress survives activity recreation through a ViewModel; process death restarts the wizard. Accepted recommendations persist.
- The initial M1/M2 APKs are historical development milestones. Navigation lifecycle handling was improved in M3 and later. Use the final APK for evaluation; milestone APKs are not separate supported releases.


## v1.1 responsiveness and live conversion

- The user-requested faster delivery changes the app's default separation from 1,500 ms to 250 ms (configurable 150–1,500 ms). An idle queue starts synchronously after preparation. A busy queue still finishes an active alert unless an urgent alert preempts it. Calibrated pulse widths and within-character timing are unchanged.
- Notification timestamps, listener receipt, preparation and vibrator submission are measured separately. Wall-clock timestamp differences are approximate. No measurement proves when the motor moved. Android/WhatsApp/Samsung delivery and vibration arbitration can still delay or suppress the result. TactileAlert cannot turn off another app's vibration; users can disable WhatsApp channel vibration themselves while leaving notifications enabled.
- MiniLM summaries are opt-in per allowed app/contact, off by default. Enabling selects SHORT_TEXT and a 40-character content limit; later edits can change the limit. Only long messages (at least 280 characters) are summarized. OTPs, calls, alarms, count code and custom patterns bypass summarization. Disabling the toggle applies to future messages and cancels pending automatic summary content where possible.
- A summary alert is two separate waveforms: identity immediately, content after inference and queue availability. If playback is stopped, listening disabled, quiet mode enabled or the rule removed/disabled, a pending summary must not restart playback. Review the original; extractive selection and text truncation can omit critical details. This is not medical or emergency interpretation.
- The live view retains at most ten allowed messages only while the Activity is in the foreground. Backgrounding, activity recreation or Clear removes these message previews. Message content is never added to persisted history. While the live screen is visible it follows new messages unless an older entry is selected. An incoming message opens the live view from Home; other screens are not interrupted.
