# Pixel Island — Privacy Policy & Data-Flow Documentation

**Effective Date:** December 2026  
**Application ID:** `com.pixelisland.app`  
**Version:** `1.0.0`

---

## 1. Core Privacy Principles

Pixel Island is engineered as a **100% offline, on-device utility**. It never collects, transmits, logs to remote servers, profiles, or sells user data.

- **No Internet Permission:** `android.permission.INTERNET` is **not** declared in `AndroidManifest.xml`. The app is technically incapable of making network requests.
- **No Accessibility Service:** Pixel Island **never** requests `BIND_ACCESSIBILITY_SERVICE`.
- **No Invasive Permissions:** Pixel Island never requests Contacts (`READ_CONTACTS`), Microphone (`RECORD_AUDIO`), Camera, Location, Call Logs, SMS, or Broad Storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_*`, `QUERY_ALL_PACKAGES`).

---

## 2. Permissions Used & Exact Purpose

| Permission | Type | Why It Is Requested | User Control |
| :--- | :--- | :--- | :--- |
| `SYSTEM_ALERT_WINDOW` | Special (Settings) | Renders the Dynamic Island capsule around the camera cutout. | Explained before opening Settings; can be disabled anytime via Master Switch or Foreground Notification "Pause Overlay". |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Special (Settings) | Enables opt-in notification previews and `MediaSessionManager` playback controls. | Explained before opening Settings; revoking access immediately wipes in-memory notification & media state. |
| `POST_NOTIFICATIONS` | Runtime (Android 13+) | Required by Android to show the foreground overlay service indicator and countdown completion alerts. | Standard Android runtime prompt. |
| `READ_PHONE_STATE` | Runtime (Optional) | Optional read-only cellular call state display (`RINGING` / `OFFHOOK`). Never answers, rejects, or records calls. | Explained in Privacy tab before prompting; app works fully without it. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Normal / FGS | Keeps the user-enabled overlay responsive without silent background hiding. | User-controlled via Master Switch & Pause notification action. |
| `VIBRATE` | Normal | Optional haptic feedback on pill taps and timer completion. | Toggleable in Customize settings. |
| `RECEIVE_BOOT_COMPLETED` | Normal | Optional auto-start of overlay after reboot. | Disabled by default; only runs if user enables both Overlay and Start on Boot. |

---

## 3. Data-Flow Architecture

```text
[Android System Events]
  ├── NotificationListenerService  ──► RAM Only (IslandStateCoordinator) ──► DynamicIslandPill UI
  │     (Cleared on dismiss, timeout, or access revocation; NEVER written to disk)
  ├── MediaSessionManager          ──► RAM Only (Track title/artist/art) ──► DynamicIslandPill UI
  ├── TelephonyCallback / CallNotif──► RAM Only (Read-only call status)  ──► DynamicIslandPill UI
  ├── BatteryManager Broadcasts    ──► RAM Only (Charge % / source / W)  ──► DynamicIslandPill UI
  └── AudioManager Stream Observer ──► RAM Only (Stream volume level)    ──► DynamicIslandPill UI

[User Preferences]
  └── Jetpack DataStore (Local private app storage: pixel_island_preferences.preferences_pb)
        Stores ONLY: pill dimensions, X/Y offsets, animation speed, accent preset,
        theme mode, module toggles, and user-selected blocked package names.
```

---

## 4. Security & System Safety Guarantees

1. **No System Control Obstruction:** Overlay coordinates are clamped by `CutoutHelper.computeSafeWindowOffsetPx` to the top status bar / cutout band and never cover navigation bars, emergency dialers, or full-screen dialogs.
2. **Lock Screen Redaction:** When `Hide Sensitive on Lock Screen` is enabled, `LockScreenMonitor` (`KeyguardManager.isKeyguardLocked`) redacts private notification titles and body text from the pill.
3. **Zero Disk Retention of Notifications:** `IslandNotificationListenerService` passes notification previews strictly into volatile `StateFlow` memory inside `IslandStateCoordinator` and discards them on timeout, swipe-dismissal, or `onListenerDisconnected()`.
