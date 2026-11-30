# 🏝️ Dyna Island

A living, breathing **Dynamic Island for Android**, inspired by iOS and HyperOS. Music, calls, timers, messages, downloads, navigation and system moments all share one smart island at the top of your screen, with many things live at once.

Native Kotlin and Jetpack Compose. Android 8.0+ (API 26). MIT licensed.

## Install

1. Download the latest `DynaIsland-vX.Y.Z.apk` from [Releases](../../releases/latest) and install it.
2. Open **Dyna Island** and follow the welcome guide (about a minute).

> **Android 13+ sideload note:** if the Accessibility switch is greyed out, open *App info → ⋮ → Allow restricted settings*, then try again. The setup guide has a button for this.

## What it does

| Live activity | Details |
|---|---|
| 🎵 Music | Any player (Strata Music, Spotify, YouTube Music, podcasts): artwork, seek bar, prev/play/next, art-matched accent colour, equalizer |
| 📞 Calls | Incoming and ongoing, with answer / decline from the island |
| 💬 Messages | Peek, expand, quick actions and **inline reply** |
| ⏱️ Timers | Built-in timers and stopwatch plus clock-app timers, with a live ring |
| ⬇️ Downloads | Any notification with a progress bar |
| 🧭 Navigation | Turn-by-turn from maps stays visible |
| ⚡ System | Charging, low battery, ringer mode, volume, Bluetooth, airplane, Do Not Disturb, flashlight |

**Multi-tasking:** several activities run at once. The most important one owns the pill, the next sits beside it as a bubble, and expanding the island lets you swipe between all of them.

## Customise everything

- **Style:** iOS, HyperOS or Minimal presets, island colour, opacity, roundness, accent (auto or fixed), border and gradient glow
- **Position & size:** auto-aligns to your camera cut-out, manual offsets, idle/compact/expanded sizes, overall scale, text size
- **Motion:** bounce and speed of the spring, peek time, auto-collapse, side bubble, haptics
- **Gestures:** tap, double-tap, long-press and four swipe directions, each mapped to any action. The idle pill has its own set (swipe down to pull the notification shade)
- **Custom controls:** build a quick-action bar from about 30 actions: flashlight, timers, screenshot, lock, back/home/recents, volume, ringer, open any app, open any link…
- **Per-app rules:** enable/disable, accent colour, hide the island inside chosen apps
- **Visibility:** hide in landscape, full-screen, on the home screen, or on the lock screen
- **Backup:** export and import all settings

## Works with your other apps

- **Strata Music:** playback appears automatically through Android's standard media session.
- **Home (launcher):** the island floats above any launcher, with an optional "hide on home screen" switch.
- **Your own apps / Tasker:** a public broadcast API lets any app post live activities. See [docs/INTEGRATION.md](docs/INTEGRATION.md).

## How it draws

Dyna Island can draw through the **Accessibility service** (`TYPE_ACCESSIBILITY_OVERLAY`, works above everything, also powers back/home/screenshot controls and per-app hiding) or through the **"Display over other apps"** permission. Automatic mode picks the best available. It never reads the content of your screen.

## Build from source

```bash
./gradlew assembleRelease
```

Requires JDK 17 and the Android SDK (API 35). CI builds every push and attaches the APK to tagged releases (`v*`).

## License

MIT
