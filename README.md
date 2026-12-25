# FrameX

![FrameX Banner](docs/assets/banner.png)

> Android performance overlay featuring live FPS metering, thermal diagnostics, and privileged gaming optimization. Works rootless through Shizuku, or with root through your root manager.

<p align="center">
  <a href="https://github.com/MaheshSharan/FrameX-Android/releases/latest">
    <img src="https://img.shields.io/github/downloads/MaheshSharan/FrameX-Android/total?style=for-the-badge&logo=android&label=Total%20Downloads&color=4CAF50" alt="Total Downloads"/>
  </a>
  <a href="https://github.com/MaheshSharan/FrameX-Android/releases/latest">
    <img src="https://img.shields.io/github/v/release/MaheshSharan/FrameX-Android?style=for-the-badge&logo=github&label=Version" alt="Version"/>
  </a>
  <a href="https://developer.android.com/about/versions/oreo">
    <img src="https://img.shields.io/badge/API-26%2B-brightgreen?style=for-the-badge&logo=android" alt="Min API"/>
  </a>
  <a href="https://kotlinlang.org">
    <img src="https://img.shields.io/badge/Kotlin-1.9-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin"/>
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-GPL--3.0-blue?style=for-the-badge" alt="License"/>
  </a>
</p>

---
> [!NOTE]
> Gaming Mode runs only the optimizations your device actually supports, checked once when Shizuku or Root connects. Everything it changes is captured first and restored when you stop.

> [!IMPORTANT]
> **Thermal shows "Unavailable"?** Open an issue with your device model, SoC, Android/ROM version and the output of `adb shell dumpsys thermalservice`.
---
## What it does

FrameX displays a fully customizable, low-overhead overlay on top of any application or full-screen title.

| Category | Telemetry & Features |
| :--- | :--- |
| **Real-Time Telemetry** | **FPS** · **CPU Frequencies** · **Thermals** *(CPU/GPU/Skin/NPU/Battery)* · **RAM Usage** · **Network Speed** · **Ping** |
| **System Optimization** | • **Crash-Safe Snapshots:** Automatic pre-game setting capture & verified restore on exit<br>• **Process Management:** Background app suspension by role & kind, plus Doze whitelisting<br>• **Recovery:** One button to restore apps left suspended<br>• **Automatic Gaming Mode:** Optional, turns on with your game and off after you leave |
| **Battery & Controls** | • **Screen-Off Pause:** Nothing is read while the screen is off (active session logs keep recording)<br>• **Battery Saver:** Optional toggle that reads only what the overlay shows<br>• **Overlay Controls:** Tap-to-collapse, notification hide/restore, and gesture locks |
| **Themes & History** | • **OLED Themes:** Pure black & wallpaper-matched colors, themed app icon<br>• **Recent Sessions:** Optional per-game FPS, temperature & power timelines with CSV export (up to 50 local logs)<br>• **Activity Log:** Detailed logs including why Android last closed the app |
| **Languages** | English plus 10 others, switchable in Settings |

---

## Requirements

- Android 8.0 (API 26) or higher
- Either [Shizuku](https://github.com/RikkaApps/Shizuku) installed and running, or a rooted device (Magisk, KernelSU). Pick the mode in System Status. CPU and GPU tuning needs root.
- Activate via Wireless Debugging (no PC needed on Android 11+) or ADB
- Works with the Sui module on rooted devices

---

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/assets/ui/onboard1.jpeg" width="150"/><br/><sub><b>Onboarding 1</b></sub></td>
    <td align="center"><img src="docs/assets/ui/onboard3.jpeg" width="150"/><br/><sub><b>Onboarding 2</b></sub></td>
    <td align="center"><img src="docs/assets/ui/dash-no-setup.jpeg" width="150"/><br/><sub><b>Dashboard (No Setup)</b></sub></td>
    <td align="center"><img src="docs/assets/ui/dash-setup-done.jpeg" width="150"/><br/><sub><b>Dashboard (Running)</b></sub></td>
    <td align="center"><img src="docs/assets/ui/setup_system.jpeg" width="150"/><br/><sub><b>System Setup</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/assets/ui/overlay_config.jpeg" width="150"/><br/><sub><b>Overlay Config</b></sub></td>
    <td align="center"><img src="docs/assets/ui/appearance_settings.jpeg" width="150"/><br/><sub><b>Appearance Settings</b></sub></td>
    <td align="center"><img src="docs/assets/ui/perfomance.jpeg" width="150"/><br/><sub><b>Gaming Mode</b></sub></td>
    <td align="center"><img src="docs/assets/ui/thermal.jpeg" width="150"/><br/><sub><b>Thermal Diagnostics</b></sub></td>
    <td align="center"><img src="docs/assets/ui/about-legal.jpeg" width="150"/><br/><sub><b>Settings & Legal</b></sub></td>
  </tr>
</table>

---

## How FPS is measured

FrameX measures frame rates directly at the Android OS compositor layer using privileged IPC calls to `SurfaceFlinger --timestats`. Because telemetry is gathered directly from the display pipeline, it adds **zero overhead** to game rendering threads or GPU pipelines.

![FPS Architecture Diagram](docs/assets/fps_measurement_architecture.svg)

---

## Build

Standard Android Gradle project. Requires **JDK 17** and **Android SDK 34**.

```bash
git clone https://github.com/MaheshSharan/FrameX-Android.git
cd FrameX-Android
./gradlew assembleDebug
```

### Checks

```bash
# Lint
./gradlew lint
python config/check_size_limits.py
sh config/check_privilege_boundary.sh

# Unit tests
./gradlew testDebugUnitTest -PtestKind=unit

# Integration tests (*IntegrationTest; need a POSIX shell, such as Git for Windows)
./gradlew testDebugUnitTest -PtestKind=integration

# End-to-end smoke test (needs a running emulator or device)
./gradlew connectedDebugAndroidTest
```

---

## Permissions

With Shizuku or root connected, **Set up everything** (System Status or onboarding) grants the ones you tick in one step. Nothing is granted without that tap.

| Permission | Why |
|---|---|
| Draw over other apps | Display the overlay on top of games |
| Foreground service | Keep the overlay alive while the screen is on |
| Wake lock | Prevent CPU sleep during an active session |
| REQUEST_IGNORE_BATTERY_OPTIMIZATIONS | Survive aggressive OEM background-kill policies |
| Receive boot completed | Restart the overlay after a reboot (off by default) or after an app update |
| Accessibility service (optional) | Detects when a selected game opens or closes, for Automatic Gaming Mode. It cannot read screen content |
| Notification access (optional) | Clears non-essential notifications during Gaming Mode |
| Internet | Ping measurement to `8.8.8.8` (Google Public DNS), and checking GitHub for FrameX updates |
| Install and delete packages | Install a downloaded FrameX update and remove a conflicting debug build |
| Access notification policy | Required to toggle Do Not Disturb mode automatically |
| Foreground service (Special Use) | Ensures Gaming Mode stays active on Android 14+ |
| Post Notifications (Android 13+) | Display session status & quick-control notification controls |
| QUERY_ALL_PACKAGES | Load installed games and apps for Game Launcher optimization |
| Shizuku or Root (your choice) | High-precision FPS metering (`SurfaceFlinger`), multi-sensor thermal diagnostics (`IThermalService`), and the Gaming Mode optimizations |

---

## Security & Privacy

- **No data collection** — no personal data is sent anywhere
- **No analytics** — no Firebase, no Crashlytics, no tracking SDKs
- **No accounts** — FrameX has no sign-in or user identity
- **No ads** — ever
- All data stays on-device

[Website](https://maheshsharan.github.io/FrameX-Android/) · [Privacy Policy](https://maheshsharan.github.io/FrameX-Android/privacy-policy) · [Support](https://maheshsharan.github.io/FrameX-Android/support)

---

## Known Limitations

A small number of metrics depend on data some device vendors don't expose. See [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md) for confirmed cases and affected devices.

---

## Credits

- [Shizuku](https://github.com/RikkaApps/Shizuku) by [RikkaW](https://github.com/RikkaApps) — the privileged API bridge that makes rootless system access possible. FrameX would not exist without it.

---

## License

Copyright (C) 2026 MaheshSharan

FrameX is free software, licensed under the GNU General Public License, version 3 or later. See [LICENSE](LICENSE). If you distribute a modified version, you must publish its source under the same licence.

Releases up to 1.6.2 were published under the MIT License and remain available under it.
