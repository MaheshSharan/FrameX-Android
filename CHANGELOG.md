# Changelog

## 1.7.0

### Fixed
- **Reordering overlay modules** no longer sticks or leaves gaps when dragging through a long list.
- **Refresh Rate Lock** now uses your screen's highest rate instead of 60 Hz.
- **Automatic Gaming Mode** applies per-game settings and saves Recent sessions.
- **Restore** keeps your own display and per-game settings, and the retry button shows in every language.
- **Suspended apps.** A slow phone no longer marks apps as impossible to suspend.
- **Stability** fixes for leaving a screen mid-change, Exit App, updates, the overlay and the Gaming Mode notification.
- **Right-to-left, landscape, contrast and screen reader** problems.
- **CPU governor** is restored when you reset a cluster.
- **FPS** marks old readings as stale and stops tracking when idle.
- **Fixed performance mode** is detected correctly.
- **Recordings** have a size limit, and the screen-off wake lock is held only while recording.
- **Updates** are rejected without a checksum and install more safely.
- **Session history** can no longer be overwritten by a session saved right at start-up.

### Added
- **Set up everything:** grant permissions in one step with Shizuku or root, and connect from onboarding.
- **Settings screen**, separate from About, with overlay gesture switches. Closes #167.
- **Themes:** pure black and wallpaper colours.
- **Battery saver** (off by default): reads only what the overlay shows and keeps no thermal history during Gaming Mode.
- **Game search**, with games listed first.
- **Start the overlay without Shizuku**, with a note when FPS is unavailable.
- **Activity log** records why Android last closed the app.
- **Themed app icon.**

### Changed
- **Nothing is read while the screen is off**, which saves battery. An active session log keeps recording. Closes #164.
- **Performance** is now **Gaming** on the home screen and **Gaming Mode** inside, and Session logs is now **Activity log**.
- **Live performance** has separate CPU, RAM and FPS cards with real readings.
- **Gaming Mode** shows automatic mode in its main card, and Recent sessions has a new backdrop.
- **Overlay** values are steadier, with clearer warnings.
- **Larger text and touch targets**, and reduced motion is respected.
- Faster start-up and one intro page.
- **Write Settings permission removed.**
- **Licence changed to GPL-3.0 or later.** Releases up to 1.6.2 stay MIT, and the Shizuku and font licences are now credited correctly.

### Removed
- **Swipe to reset device defaults.** Gaming Mode already restores your settings when it ends. Closes #155.

## 1.6.2

### Fixed
- **Automatic Gaming Mode** no longer stops while you are still playing, and reliably turns off after you leave the game. Closes #160.
- **Apps stuck suspended.** Restores are now verified, and recovery data is saved before anything changes.
- **Do Not Disturb and notifications.** Your setting is restored and never loosened; calls, alarms, navigation and media stay.
- **FPS and metrics.** Added a fallback for devices with no FPS reading, and fixed values overwriting each other.
- **Updates.** Partly downloaded files are never installed, and install failures are now shown.

### Added
- **10 new languages** with an in-app language switcher.
- **Recent sessions** (off by default): per-game FPS, temperature and power, with charts and CSV export.
- **Suspended apps recovery** button on the Performance screen.
- **Overlay controls.** Tap to collapse, hide temporarily from the notification, and a live FPS graph in Expanded mode.
- **Share session logs** as a file.

### Changed
- **The overlay no longer starts after a reboot** unless you enable it in About > Startup.
- **Boost RAM** closes more running apps while keeping essential ones.
- **Usage Access permission removed.**
- Polling runs only while a screen or the overlay needs it, which saves battery.

## 1.6.1

### Fixed
- **Apps not suspended when Gaming Mode activates.** Messengers, browsers, AI apps and VPN clients were kept running because FrameX protected every app that could handle SMS, voice assistant or VPN requests, not just the one you chose. Now only the app that actually holds each role is kept, and a VPN client is kept only while a VPN is connected.
- **Ghost overlay border looked the same as the others.** Ghost is now a dashed outline, so it is clearly different from Accent, Subtle and None. The Overlay screen preview also shows your saved background, border and text style.
- **Battery temperature on the Thermal screen.** Time with no reading now shows as a gap in the charts instead of a drop to zero, a thermal-service reading fills in when the battery reports none, and the screen keeps the same width as other screens.

### Added
- **Automatic Gaming Mode.** Optional and off by default. Enable it in About > Auto Gaming Mode and grant the event-driven Accessibility service to turn Gaming Mode on when a selected game opens (with a brief `"FrameX Gaming Mode Activated"` overlay banner) and off 10 seconds after you leave, with zero background polling and no persistent watchdog notification. A session you started by hand is never stopped, and one you stop by hand is not restarted until you reopen the game. Closes #123.
- **Seasonal Holiday Theme.** Subtle Christmas touches (Santa-hat logo, falling snowflakes on Splash and Dashboard, and hanging string lights under the Dashboard header) active through January 2, with a toggle in About > Seasonal Effects.
- **Switch apps while Gaming Mode runs.** In App Whitelist and the Deep Freeze list, switch an app off to suspend it now or on to bring it back, without restarting Gaming Mode. Apps that are still running sit at the top.
- **Remember my choices.** A checkbox under the lists saves your live switches for the next activation. Leave it off to keep changes to the current session.
- **Switches for default apps.** The default SMS, phone, home, browser, assistant, keyboard, accessibility, autofill and active VPN apps now have a switch too. FrameX keeps them running by default and shows a warning before you suspend one.
- **Session Logs for app suspension.** The log now shows which apps were suspended, which were kept and why, any that failed, live switches, and the restore on deactivation.

### Changed
- **No more built-in app lists.** Gaming Mode no longer relies on lists of Google, Vivo, Samsung or other apps. It suspends every app you installed, and with Deep Freeze on it also suspends system apps that have a launcher icon. Core system software is never touched.
- **Deep Freeze controls system apps.** Vendor apps that used to be suspended even with Deep Freeze off are now suspended only when it is on.
- **Boost RAM** no longer force-stops apps that hold a default role such as your keyboard or SMS app.
- Works the same in Shizuku and Root mode.
