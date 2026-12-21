# Changelog

## 1.6.2

### Fixed
- **Automatic Gaming Mode stopped while you were still playing.** Switching to the keyboard, a notification shade or another window no longer ends the session; it stops only once the game has actually left the screen. Closes #160.
- **Automatic Gaming Mode sometimes never turned off.** It kept running after you left the game when Android reconnected the detection service, and on vivo OriginOS it missed leaving the game altogether. It now ends 10 seconds after the game leaves the screen.
- **FPS reading on devices without a usable frame-timing source.** The ring-buffer fallback is hardened: it latches after repeated misses, ignores stale entries and handles midnight rollover. Refs #153.
- **Suspended apps that stayed suspended.** Unsuspending is now checked against Android's own state, and the recovery record is saved before any change is made. Refs #156, #159.
- **Do Not Disturb, calls and running apps.** Your previous Do Not Disturb setting is restored, call notifications stay allowed, and Boost RAM only closes apps that are running and not protected.
- **Metrics overwriting each other.** FPS, thermal and CPU collectors no longer clobber each other's values, and polling runs only while a screen that shows it is open.
- **Privilege connection.** Shizuku and Root detection no longer restart each other, and the in-app ping is tried first.
- **Software update.** Install failures are shown instead of being silent, a partly downloaded file is never offered, and the same install flow is used from Splash and About.
- **Session log export** no longer touches the log being recorded, and the device name shows consistently.
- **Untranslated text.** Dialogs, Performance screen text, Session Studio labels, durations, update messages, capability badges and the setup guide now follow your language in all 11 supported languages.
- **Frame Time with no game running** shows no reading instead of a misleading value from a still screen.
- **Do Not Disturb is never loosened.** If yours is already stricter than priority-only, Gaming Mode leaves it as it is.
- **Apps Android refuses to suspend** (some vivo system apps) are remembered and skipped in later sessions.
- **Session log success rate** counts only succeeded and failed entries.

### Added
- **Suspended apps recovery.** The Performance screen lists apps FrameX suspended and offers a single button to restore them all, also after a crash or restart.
- **Recent sessions.** Optional and off by default (About > Recent sessions). Each game session keeps a timeline of the metrics you choose; the Dashboard shows the latest three, and each opens a detail screen with average FPS, performance and thermal figures and synchronized charts that can be shared as CSV.
- **Share the session log as a file**, next to copying it.

### Changed
- **Boost RAM** closes more running apps and compacts memory on rooted devices, while keeping your keyboard, phone, SMS, launcher and the active game.
- **Usage Access permission removed.** FrameX no longer asks for it or declares it.
- **The overlay no longer starts by itself after a reboot.** Turn on About > Startup > Start overlay after reboot to get the old behaviour.
- **Game Launcher cards** show only the game; tap to configure.
- **Privacy and permission documentation** now lists every permission FrameX actually uses.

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
