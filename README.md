# DataADB — Mobile Data to Wireless Debugging Automation

**DataADB** is a native Android (Kotlin + Jetpack Compose + Material 3) utility that monitors cellular Mobile Data transitions and attempts to automatically enable Wireless Debugging (`adb_wifi_enabled = 1`) even when Wi-Fi is turned off.

> **Roman Urdu Summary:** Ye app Mobile Data (internet) kholne par background service ke zariye automatically Wireless Debugging ON karne ki koshish karti hai. Pehli dafa `WRITE_SECURE_SETTINGS` permission ADB se grant karna zaroori hai, aur stock Android 11+ mein Wi-Fi na hone ki soorat mein app OS block ko detect karke working alternatives (Root TCP/IP port `5555`, `adb tcpip 5555`, ya custom ROM) suggest karti hai.

---

## Features

- **Auto-Trigger Foreground Monitor (`MonitorService`)**: Watches cellular (`TRANSPORT_CELLULAR`) and Wi-Fi (`TRANSPORT_WIFI`) transitions via `ConnectivityManager.NetworkCallback`.
- **Bagair Wi-Fi Trigger Rule**: Optionally fires only when Mobile Data is active *without* Wi-Fi.
- **OS Verification Check**: Writes `Settings.Global.putInt("adb_wifi_enabled", 1)` and re-checks after 650 ms to verify whether Android kept Wireless Debugging ON or reverted it.
- **Optional Root TCP/IP Fallback**: On rooted devices, optionally executes `su -c` to switch `adbd` to TCP/IP mode on a custom port (default `5555`).
- **Quick Settings Tile (`WirelessDebugTileService`)**: Toggle auto-monitoring directly from the Android notification shade.
- **Boot Auto-Start (`BootReceiver`)**: Automatically restarts monitoring after reboot when enabled.
- **Live Setup & Diagnostics**:
  - Real-time permission checklist (`WRITE_SECURE_SETTINGS`, Developer Options, USB Debugging, Notifications)
  - One-tap copy & share for `adb shell pm grant`, `adb tcpip`, and `adb connect <LIVE_IP>:<PORT>`
  - Direct shortcuts to Developer Options and Battery Optimization settings
- **Activity Logs**: Persisted, filterable timeline of network events, triggers, and warnings.

---

## One-Time Permission Setup

Because `adb_wifi_enabled` is a protected system setting, grant `WRITE_SECURE_SETTINGS` once via ADB (PC or Shizuku/Termux):

```bash
adb shell pm grant com.aistudio.dataadb.rxkptv android.permission.WRITE_SECURE_SETTINGS
```

*(Optional)* For classic TCP/IP debugging over USB once:

```bash
adb tcpip 5555
adb connect <PHONE_IP>:5555
```

---

## Important Android Limitation (No Wi-Fi)

On stock Android 11–16+, `AdbDebuggingManager` enforces an active Wi-Fi connection before keeping native Wireless Debugging (`adb_wifi_enabled = 1`) turned on. If the OS reverts the toggle while Wi-Fi is off, **DataADB** detects it immediately and logs the exact outcome. Working alternatives:

1. **Custom ROM / Patched OEM** that permits cellular `adb_wifi_enabled`.
2. **Rooted Device**: Enable **Root TCP/IP Fallback** in the Control tab (works without Wi-Fi on port `5555`).
3. **One-Time USB / Hotspot**: Run `adb tcpip 5555` over USB or connect via a hotspot.

---

## Build Instructions

### Requirements
- JDK 17+
- Android SDK (compileSdk 37, minSdk 24, targetSdk 37)

### Build Debug APK

```bash
./gradlew :app:assembleDebug
```

Output APK location:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Run Unit Tests

```bash
./gradlew :app:testDebugUnitTest
```

### Automated Builds (GitHub Actions)
This repository includes `.github/workflows/android-build.yml`, which automatically runs unit tests, builds the debug APK, and uploads `DataADB-debug-apk` as a downloadable artifact on every push or pull request to `main`.

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # Adaptive Compose shell (NavigationBar / NavigationRail)
├── data/
│   ├── AppPreferences.kt                # SharedPreferences + StateFlow config & persisted logs
│   └── Models.kt                        # Immutable state & domain models
├── service/
│   ├── BootReceiver.kt                  # Restarts monitor after reboot/update
│   ├── MonitorService.kt                # Foreground network & Settings observer service
│   └── WirelessDebugTileService.kt      # Quick Settings tile toggle
├── system/
│   └── SystemAdbController.kt           # Settings.Global, ConnectivityManager, & Root TCP helper
└── ui/
    ├── MainViewModel.kt                 # MVVM ViewModel with live callbacks
    ├── components/CommonComponents.kt   # Animated pulse orb, telemetry tiles, copy cards
    ├── screens/
    │   ├── ControlScreen.kt             # Hero dashboard, telemetry, manual triggers, rules
    │   ├── SetupScreen.kt               # Checklist, Android note, copyable ADB commands
    │   └── LogsScreen.kt                # Filterable activity history
    └── theme/                           # Material 3 dark/light Precision Cyber-Utility theme
```

---

## License

Provided as-is for personal development and debugging workflows. Do not expose ADB over untrusted public networks.
