# Exact manifest inventory

Generated from the final debug merged manifest, including AndroidX dependencies. The complete XML is in `artifacts/verification/final-merged-manifest.xml`.

## Requested permissions

- `android.permission.VIBRATE`
- `android.permission.WAKE_LOCK`
- `android.permission.POST_NOTIFICATIONS`
- `android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
- `android.permission.RECEIVE_BOOT_COMPLETED`
- `android.permission.SCHEDULE_EXACT_ALARM`
- `android.permission.FOREGROUND_SERVICE`
- `android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED`
- `android.permission.FOREGROUND_SERVICE_MICROPHONE`
- `android.permission.RECORD_AUDIO`
- `android.permission.SEND_SMS`
- `android.permission.ACCESS_FINE_LOCATION`
- `android.permission.ACCESS_COARSE_LOCATION`
- `android.permission.ACCESS_NETWORK_STATE`
- `org.tactilealert.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`

`INTERNET`, `READ_CONTACTS`, `READ_PHONE_STATE` and `READ_SMS` are absent. Notification listener, tile, accessibility, and job-service binding permissions are attached to their services rather than requested as user permissions.

WAKE_LOCK supports queued screen-off haptics and foreground audio. FOREGROUND_SERVICE_SYSTEM_EXEMPTED supports haptic-only alarm continuation while exact-alarm access is granted. ACCESS_COARSE_LOCATION accompanies fine-location requests on Android 12+. ACCESS_NETWORK_STATE is contributed by WorkManager; it confers no network transmission capability. The app-specific signature permission is contributed by AndroidX to protect dynamic receivers.

## Declared permission definitions

- `org.tactilealert.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, protection level `signature`.

## Application and components

Application: `org.tactilealert.TactileApp`. `allowBackup=false`, `fullBackupContent=false`, explicit cloud and device-transfer exclusions. One exported launcher Activity.

| Type | Class | Exported | Binding permission / foreground type |
|---|---|---|---|
| activity | `org.tactilealert.MainActivity` | true |  |
| service | `org.tactilealert.service.AlertListener` | true | android.permission.BIND_NOTIFICATION_LISTENER_SERVICE |
| receiver | `org.tactilealert.service.ReminderReceiver` | false |  |
| receiver | `org.tactilealert.service.RebootReceiver` | false |  |
| service | `org.tactilealert.service.ReminderService` | false | systemExempted |
| service | `org.tactilealert.service.SoundService` | false | microphone |
| service | `org.tactilealert.service.SosTile` | true | android.permission.BIND_QUICK_SETTINGS_TILE |
| receiver | `org.tactilealert.service.SmsResultReceiver` | false |  |
| service | `org.tactilealert.service.VolumeReplayService` | true | android.permission.BIND_ACCESSIBILITY_SERVICE |
| provider | `androidx.startup.InitializationProvider` | false |  |
| service | `androidx.work.impl.background.systemalarm.SystemAlarmService` | false |  |
| service | `androidx.work.impl.background.systemjob.SystemJobService` | true | android.permission.BIND_JOB_SERVICE |
| service | `androidx.work.impl.foreground.SystemForegroundService` | false |  |
| receiver | `androidx.work.impl.utils.ForceStopRunnable$BroadcastReceiver` | false |  |
| receiver | `androidx.work.impl.background.systemalarm.ConstraintProxy$BatteryChargingProxy` | false |  |
| receiver | `androidx.work.impl.background.systemalarm.ConstraintProxy$BatteryNotLowProxy` | false |  |
| receiver | `androidx.work.impl.background.systemalarm.ConstraintProxy$StorageNotLowProxy` | false |  |
| receiver | `androidx.work.impl.background.systemalarm.ConstraintProxy$NetworkStateProxy` | false |  |
| receiver | `androidx.work.impl.background.systemalarm.RescheduleReceiver` | false |  |
| receiver | `androidx.work.impl.background.systemalarm.ConstraintProxyUpdateReceiver` | false |  |
| receiver | `androidx.work.impl.diagnostics.DiagnosticsReceiver` | true | android.permission.DUMP |
| service | `androidx.room.MultiInstanceInvalidationService` | false |  |
| receiver | `androidx.profileinstaller.ProfileInstallReceiver` | true | android.permission.DUMP |

## Permission timing

- Notification access: system settings after the plain-language explanation and sideload guidance. Default rules deny all apps.
- POST_NOTIFICATIONS: requested from Health with an explanation; faults/self-tests report denial.
- Battery optimization and exact alarms: explicit system settings buttons. Exact scheduling is checked before saving an alarm.
- RECORD_AUDIO: requested only from Sound Alerts after disclosure; the microphone foreground service starts only from that screen.
- SEND_SMS: requested only from SOS setup. The system phone-contact picker grants access to the selected number, without READ_CONTACTS.
- Fine/coarse location: optional in SOS setup; a foreground one-shot is used during confirmation, with permission checks and a five-minute freshness limit.
- Accessibility service: OFF by default; explicit in-app disclosure/feature flag and separate system enablement; key filtering only, no window content or requested accessibility events.

Optional denial does not grant fallback privileges. Manufacturer/installer restrictions cannot be bypassed.
