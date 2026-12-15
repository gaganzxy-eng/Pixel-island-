# Pixel Island

**Pixel Island** is a privacy-first, OLED-black Dynamic Island application built for **Google Pixel 10** using Kotlin, Jetpack Compose, Material 3, MVVM, Coroutines, and Jetpack DataStore.

- **Package Name (`applicationId`)**: `com.pixelisland.app`
- **Version**: `1.0.0`
- **Target Device**: Google Pixel 10 (center punch-hole `DisplayCutout` aware, adaptive across orientations)

---

## Core Features

1. **Dynamic Island System Overlay (`IslandOverlayService`)**
   - Uses `TYPE_APPLICATION_OVERLAY` inside a `specialUse` Foreground Service with `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`.
   - Reads `WindowMetrics` & `DisplayCutout` bounds via `CutoutHelper` with edge-safe clamping so the capsule never clips off-screen or overlaps gesture bars.
   - Supports **Idle**, **Compact**, **Minimal (dual split pill)**, **Expanded**, and **Calibration** states with elastic `spring()` physics.
   - Tap to expand/collapse, long-press to toggle live drag calibration, and swipe up to dismiss transient cards.

2. **In-Memory Notifications (`IslandNotificationListenerService`)**
   - Opt-in `NotificationListenerService` with per-app allow/block filters (`InstalledAppsProvider` using least-privilege launcher `<queries>`).
   - Privacy controls: hide notification text previews, redact sensitive notifications when device is locked (`KeyguardManager`), and clear RAM immediately upon dismissal or listener revocation.

3. **Live Media Controls (`MediaMonitor`)**
   - Uses `MediaSessionManager` + `MediaController.Callback` for album art, track title, artist, interpolated playback progress, seek scrubber, Play/Pause, Next/Previous, and launch playback app.

4. **Read-Only Call State (`CallMonitor`)**
   - Displays incoming/ongoing call state and live duration using `TelephonyCallback` (when optional `READ_PHONE_STATE` is granted) and `Notification.CATEGORY_CALL`.
   - **Never** answers, rejects, or records calls. Provides an "Open Phone" shortcut (`TelecomManager.showInCallScreen` / notification intent).

5. **Charging & Full-Charge Monitor (`BatteryMonitor`)**
   - Listens to `ACTION_BATTERY_CHANGED`, `ACTION_POWER_CONNECTED`, and `ACTION_POWER_DISCONNECTED` for charge source (`Fast Charge`, `USB`, `Pixel Stand / Qi`), estimated wattage, battery percentage, and optional 100% full-charge pulse.

6. **Animated Volume HUD (`VolumeMonitor`)**
   - Observes system stream volume updates via `AudioManager` and `Settings.System` observer without recording or capturing audio. Includes interactive slider and mute toggle in the expanded card.

7. **Timers & Stopwatch (`TimerEngine`)**
   - Built-in drift-free `SystemClock.elapsedRealtime()` countdown presets (`1m`, `5m`, `10m`, `25m`) and stopwatch with lap tracking, pause/resume, `+1m`, and completion alert.

8. **Studio, Customization & Permissions Dashboard**
   - Interactive **Pixel 10 Bezel Live Preview** inside both Studio and Customize tabs.
   - Full customization persisted in **Jetpack DataStore**: width, height, corner radius, cutout gap, X/Y offset, top margin, spring animation speed, auto-collapse timeout, accent colors, OLED dark/system/light themes, haptics, and boot auto-start.

---

## Architecture

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge host, onboarding gate, adaptive NavigationBar / NavigationRail
├── ui/theme/                        # OLED palette, bundled Google Fonts (Space Grotesk, Plus Jakarta Sans, JetBrains Mono)
└── pixelisland/
    ├── PixelIslandApp.kt            # Application dependency container & DataStore-to-Coordinator sync
    ├── model/IslandModels.kt        # Immutable state models, activities, cutout metrics, settings bounds
    ├── data/
    │   ├── SettingsRepository.kt    # Jetpack DataStore persistence with clamping & defaults reset
    │   └── InstalledAppsProvider.kt # Launcher-only app list query (no QUERY_ALL_PACKAGES)
    ├── system/
    │   ├── IslandStateCoordinator.kt# Prioritized in-memory state machine & transient timeouts
    │   ├── CutoutHelper.kt          # DisplayCutout inspection & edge-safe WindowManager positioning
    │   ├── PermissionHelper.kt      # Special & runtime permission checks and Settings intents
    │   ├── TimerEngine.kt           # Countdown & stopwatch engine
    │   ├── BatteryMonitor.kt        # Charging state & wattage estimator
    │   ├── VolumeMonitor.kt         # AudioManager stream monitor
    │   ├── MediaMonitor.kt          # MediaSessionManager controller bridge
    │   ├── CallMonitor.kt           # Read-only TelephonyCallback + call notification bridge
    │   └── LockScreenMonitor.kt     # Keyguard lock state monitor
    ├── service/
    │   ├── IslandOverlayService.kt  # WindowManager TYPE_APPLICATION_OVERLAY Compose service
    │   ├── OverlayLifecycleOwner.kt # Lifecycle/SavedState/ViewModelStore owner for WindowManager ComposeView
    │   ├── IslandNotificationListenerService.kt
    │   └── BootCompletedReceiver.kt
    └── ui/
        ├── PixelIslandViewModel.kt
        ├── components/DynamicIslandPill.kt
        └── screens/ (OnboardingScreen, StudioScreen, CustomizeScreen, ModulesScreen, PrivacyPermissionsScreen)
```

---

## Build & Installation Instructions

### Prerequisites
- Android Studio Ladybug / Meerkat+ or JDK 17+ with Android SDK (API 36)
- Google Pixel 10 (or Android 14–16 device) with USB Debugging enabled for `adb` installation

### Build Debug APK
```bash
./gradlew :app:assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`

### Build Release APK / Bundle
Configure release signing environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) or Android Studio's **Generate Signed App Bundle / APK** wizard:
```bash
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

### Run Automated Unit & Robolectric UI Tests
```bash
./gradlew :app:testDebugUnitTest
```

### Install on Google Pixel 10
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Verification & Honest Hardware Notes

- **Verified in Automated Build & JVM/Robolectric Suite**: Gradle debug & release compilation, DataStore persistence & bounds clamping, `CutoutHelper` coordinate clamping, `IslandStateCoordinator` priority/split/privacy logic, `DynamicIslandPill` Compose UI expansion/timer/dismissal interactions, onboarding flow, privacy dialog, and manifest permission boundary checks.
- **On-Device Pixel 10 Manual Checks Recommended**: Because the cloud build environment has no physical Pixel 10 or ADB emulator attached, live cross-app `WindowManager` overlay rendering over third-party apps, `NotificationListenerService` binding with real third-party media apps (Spotify/YouTube Music), and Pixel wireless charging current telemetry should be verified directly on a physical Pixel 10 after installing `app-debug.apk`.
