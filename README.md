# SENTINEL — a landscape workspace launcher

An Android home screen (package `com.kalx.sentinel`) built with Kotlin and Jetpack Compose. It is designed for landscape and works offline, with no root and no accessibility service. Usage data stays on the device.

The design is deliberately plain: solid surfaces, 1 dp borders, one accent colour, Inter for text and JetBrains Mono for figures. It has no gradients, shadows or glass effects.

## The workspace

A sidebar on the left lists the five pages. Swipe up or down on a page to move between them, or use the arrows and dots on the right edge. Swiping inside a list only scrolls that list: reaching its end never changes the page. Home always brings you back to page 1, and Back returns to Home before doing anything else. There's no swipe-up drawer, and SENTINEL doesn't touch the notification shade or Android's navigation gestures.

| Page | Contents |
|---|---|
| **1 · Home** | Clock, date and next alarm; greeting; today's objective; next task (tap ✓ to complete it); day progress and tasks done; up to 12 pinned apps (drag, or TalkBack actions, to reorder); focus timer; battery and network. |
| **2 · Apps** | Every launchable app with its real icon and name. Search; filters for Pinned, With limits, the app's declared category (Productivity, Social, Media, Games, News, Maps, Other), Installed by you, System and Work profile. Hold an app for Open, Pin to Home, Daily limit, App info and Uninstall. |
| **3 · Screen time** | Total time today, a daily goal with time left, per-app time with each limit's used and remaining time, apps over their limit, and a 24-hour chart. Tap an app to set its limit. |
| **4 · Activity** | Last app used, apps Android reports as running a foreground service, today's app sessions (each with times and duration, marked Recently active / Foreground service), plus battery, network, storage, memory, uptime and SENTINEL's own status (timer service, permissions, next limit check, default home). |
| **5 · Planner** | Add tasks for today or the next six days, with an optional time and a priority. Check them off, delete them, or move overdue tasks to today. Also shows today's schedule with a "now" line, and upcoming tasks. |

**Tools** (calculator, scratchpad, developer info, time, encoders, memory monitor) and **Settings** open over the workspace from the sidebar.

### Focus timer

Choose 10–90 minutes, then Start / Pause / Resume / Reset. While it runs, a foreground service shows a live countdown notification with Pause and Stop. When the session ends you get a "Focus session complete" notification, even if you're in another app; tapping it opens SENTINEL. The timer is stored as an end time, so it survives SENTINEL being closed.

### Screen time, limits and goal

All figures come from Android's usage history (`UsageStatsManager` events since local midnight). An app's time runs from when it comes to the front until another app replaces it or the screen turns off, which is how Android's own tools count. SENTINEL and the system UI aren't counted. Packages SENTINEL can't name are grouped as "Other system components".

- **Per-app limits** (15 min – 3 h): one notification when an app reaches its limit, at most once per app per day. Limits reset at local midnight.
- **Daily goal** (1–6 h total): one notification when you reach it.
- Limits and the goal persist across restarts and reboots; checks are re-armed at boot.

**Limits notify; they do not block.** A home screen has no way to stop another app. Blocking would need an Accessibility service or device-owner (MDM) control, which SENTINEL deliberately doesn't use.

### Command palette

Open it with Search in the sidebar. With a hardware keyboard, press Ctrl+K or just start typing; Page Up and Page Down change pages. It accepts app names, arithmetic (`0xFF & 0b1010`, `2**10`), and commands: `task …`, `timer 25`, `focus …`, `note …`, `home` / `apps` / `screentime` / `activity` / `planner`, `theme graphite|terminal|amber|paper`, `uuid`, `token`, `epoch`, `b64`, `url`, `sha256`, `md5`, `hex` / `bin` / `oct`, `help`.

### Personalisation and accessibility

- Themes: Graphite (default), Terminal, Amber (all dark) and Paper (light).
- Background: solid, or your wallpaper under a strong tint.
- 12- or 24-hour clock, optional seconds, status bar shown or hidden.
- Text size on top of Android's own, high contrast, and reduce motion (no animations).
- TalkBack labels and roles throughout, Previous / Next page buttons, and Move / Remove actions so arranging never needs dragging.

## Permissions

Each special permission is requested only when you turn on the feature that needs it, with an explanation first. Without it, SENTINEL shows what's missing and never pretends otherwise.

| Permission | Why | When it's asked |
|---|---|---|
| `POST_NOTIFICATIONS` (Android 13+) | Timer-finished, limit and goal notifications | The first time you start a timer or set a limit or goal |
| `PACKAGE_USAGE_STATS` (Usage access) | Screen time, limits, Activity page | You open Settings › Usage access from the Screen time page |
| `SCHEDULE_EXACT_ALARM` (optional) | On-time limit checks | "Allow precise alerts" on Screen time or in Settings |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `WAKE_LOCK` | Keep a running focus session alive and on time | Install-time; used only while a session runs |
| `RECEIVE_BOOT_COMPLETED` | Re-arm limit checks after a reboot | Install-time |
| Network / Wi-Fi / Bluetooth state, `SET_ALARM`, `REQUEST_DELETE_PACKAGES` | Status display, opening the alarm app, uninstall dialog | Install-time |

SENTINEL has no internet permission and no analytics. Nothing leaves the device.

## Build and install

Requires JDK 17 and the Android SDK (compileSdk 37.2).

```
./gradlew assembleRelease        # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest      # unit tests
./gradlew lintDebug
adb install -r app/build/outputs/apk/release/app-release.apk
```

Then press Home and choose SENTINEL, or use Settings › Launcher › Set as home.

## Android limits, stated plainly

- A launcher **can't** disable the notification shade, status bar, navigation bar or lock screen.
- Android doesn't let apps list other apps' processes. The Activity page shows only what the usage history records: foreground sessions and foreground-service start/stop events. Services started before about 22:00 yesterday may not appear. Other background work is invisible to a launcher, so it isn't shown.
- Limit checks run on scheduled alarms. Without "Alarms & reminders" access, Android may deliver them late, sometimes by 10 minutes or more. With it, they're on time.
- Some phone makers stop background work aggressively. If a limit alert is missing, exempting SENTINEL from battery optimisation can help.
- Landscape is requested with `sensorLandscape`. Android 16+ ignores this on large screens, where the layout adapts instead.

## Project layout

```
domain/          pure Kotlin: models, search, clock, focus timer, usage calculator & limits, planner, tools
data/            apps (LauncherApps + disk cache), device monitors, settings (DataStore),
                 usage (UsageStatsManager, alert scheduling), timer (foreground service), notify (channels)
ui/workspace     sidebar, vertical pager, page indicator
ui/home, ui/applications, ui/screentime, ui/activity, ui/planner   the five pages
ui/palette, ui/toolbox, ui/settings, ui/components, ui/theme
```

Fonts: Inter and JetBrains Mono, both under the SIL Open Font License (see `licenses/`).
