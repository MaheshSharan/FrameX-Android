# Changelog

## Unreleased

### Fixed
- **Apps not suspended when Gaming Mode activates.** Messengers, browsers, AI apps and VPN clients were kept running because FrameX protected every app that could handle SMS, voice assistant or VPN requests, not just the one you chose. Now only the app that actually holds each role is kept, and a VPN client is kept only while a VPN is connected.

### Added
- **Switch apps while Gaming Mode runs.** In App Whitelist and the Deep Freeze list, switch an app off to suspend it now or on to bring it back, without restarting Gaming Mode. Apps that are still running sit at the top.
- **Remember my choices.** A checkbox under the lists saves your live switches for the next activation. Leave it off to keep changes to the current session.
- **Switches for default apps.** The default SMS, phone, home, browser, assistant, keyboard, accessibility, autofill and active VPN apps now have a switch too. FrameX keeps them running by default and shows a warning before you suspend one.
- **Session Logs for app suspension.** The log now shows which apps were suspended, which were kept and why, any that failed, live switches, and the restore on deactivation.

### Changed
- **No more built-in app lists.** Gaming Mode no longer relies on lists of Google, Vivo, Samsung or other apps. It suspends every app you installed, and with Deep Freeze on it also suspends system apps that have a launcher icon. Core system software is never touched.
- **Deep Freeze controls system apps.** Vendor apps that used to be suspended even with Deep Freeze off are now suspended only when it is on.
- **Boost RAM** no longer force-stops apps that hold a default role such as your keyboard or SMS app.
- Works the same in Shizuku and Root mode.
