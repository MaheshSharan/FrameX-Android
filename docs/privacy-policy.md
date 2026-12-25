---
layout: default
title: Privacy Policy – FrameX
description: Privacy policy for the FrameX Android application
---

# Privacy Policy — FrameX

**Effective date:** December 25, 2026  
**App:** FrameX – FPS Meter & Performance Overlay  
**Developer:** MaheshSharan  
**Contact:** [Open a GitHub issue](https://github.com/MaheshSharan/FrameX-Android/issues)

---

## Summary

FrameX does not collect, transmit, or share any personal data.  
There are no accounts, no analytics, and no tracking of any kind.

---

## Data Collection

FrameX **does not** collect:

- Personal information (name, email, phone number)
- Device identifiers or advertising IDs
- Location data
- Usage statistics or analytics
- Crash reports sent to external servers

---

## Data Storage

All user preferences (overlay position, appearance settings, enabled metrics, and gaming mode whitelist) are stored **locally on your device**. If you turn on Recent sessions, FrameX also stores the game name and performance readings of each session on your device, keeping at most 50. Nothing leaves your device unless you share it yourself.

---

## Permissions Explained

If you choose **Set up everything**, FrameX uses Shizuku or root to grant itself only the permissions you tick. It never grants anything to another app, and you can revoke each one in Android settings.

| Permission | Purpose |
|---|---|
| Draw over other apps | Display the performance overlay on top of games and apps |
| Foreground service | Keep the overlay running while the screen is on |
| Wake lock | Prevent CPU sleep during an active monitoring session |
| Request ignore battery optimizations | Survive aggressive OEM background-kill policies |
| Receive boot completed | Restart the overlay after a reboot if you enable it, or after an app update |
| Accessibility service (optional) | Detects which app window is in front so Automatic Gaming Mode can start and stop. It cannot read screen content, and nothing is stored or sent |
| Notification access (optional) | Dismisses non-essential notifications during Gaming Mode. Notification content is not stored or sent |
| Internet | Used to measure network latency (ping to `8.8.8.8`, Google Public DNS) and to check GitHub for new FrameX releases and download the update file you choose to install. No personal data or browsing data is transmitted. |
| Install and delete packages | Hand a downloaded FrameX update to the system installer, and uninstall a debug build that conflicts with the release signature. |
| Query all packages | List installed apps and games so you can choose what to protect or suspend. |
| Access notification policy | Required to toggle Do Not Disturb mode during Gaming sessions. |
| Foreground service (Special Use) | Ensures Gaming Mode stays active on Android 14+ devices. |

---

## Shizuku

FrameX uses the [Shizuku API](https://github.com/RikkaApps/Shizuku) to access system telemetry (frame timing, CPU frequency, RAM) without requiring root. Shizuku is a separate application developed by RikkaApps.

- FrameX does not transmit data via Shizuku
- FrameX is not affiliated with Shizuku or RikkaApps
- Shizuku's own privacy practices are governed by its [documentation](https://github.com/RikkaApps/Shizuku)

---

## Third-Party Services

FrameX uses **no** third-party analytics SDKs, advertising networks, or tracking services.  
No SDK from Google Analytics, Firebase, Crashlytics, Amplitude, Mixpanel, or similar services is included.

---

## Children

FrameX does not knowingly collect data from children or anyone. It collects no data at all.

---

## Changes to This Policy

If this policy is updated, the new version will be published at this URL with a revised effective date. Significant changes will also be noted in the app's release notes.

---

## Contact

For any privacy-related questions, please [open an issue](https://github.com/MaheshSharan/FrameX-Android/issues) on the GitHub repository.
