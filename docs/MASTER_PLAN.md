# Dyna Island — Master Plan

How the real thing works, how Android copies it, and what Dyna Island does about each part.

## 1. What iOS actually does

- **Compact.** One live activity hugs the camera, with a leading view (left: icon or art) and a trailing view (right: the one number that matters: time left, timer, visualizer). Its width varies with the content.
- **Minimal.** With two activities, one stays attached to the camera pill and the other detaches into a small circle beside it.
- **Expanded.** Opens on long-press or when an alerting update arrives (incoming call, timer done). Tap opens the app. Tapping outside closes it.
- **Motion.** One continuous shape that morphs (width, height and corner radius together on a single critically-damped spring). The content cross-fades with a slight scale, and nothing ever pops or jumps in size.
- **Discipline.** Only *live, ongoing* things live there. Quick system blips (ringer, AirPods) show briefly and leave. Nothing is drawn under the camera.

## 2. How Android does it

| | How | Lesson for us |
|---|---|---|
| **Xiaomi Hyper Island (HyperOS 3)** | Built into SystemUI, fed by apps' ongoing notifications | Music, timers, calls, deliveries and navigation come from notifications, and the island is the visual skin |
| **Android 16 Live Updates** | Promoted ongoing notifications (`FLAG_PROMOTED_ONGOING`, `ProgressStyle`) become a status-bar chip | These notifications are the cleanest data source for "live" things, so read them first |
| **Third-party apps (dynamicSpot and others)** | An accessibility-service overlay around the camera cut-out | This is the only way a normal app can do it. The quality differences come from window handling |

## 3. Architecture decisions

1. **Draw in a window that never resizes.** Resizing a window every animation frame makes the system re-layout it, and that is the stutter. Android 12+ blocks touches through normal overlays, but accessibility overlays are trusted. So with the accessibility service on, a full-width, fixed-size, touch-through **canvas** draws the island, and a tiny invisible **touch window** follows the pill and forwards input (`overlay/CanvasHost.kt`).
2. **One morphing container.** `AnimatedContent` + `SizeTransform` with exact sizes per mode (idle, compact, peek, expanded), plus a corner spring, so the shape and content animate as one.
3. **Fallback.** Without accessibility, the overlay-permission window is resized ahead of each animation (less smooth, still works).
4. **Data first from notifications** (calls, timers, navigation, deliveries, Live Updates), then media sessions, then system broadcasts.
5. **Real timers belong to the Clock app.** Quick timers are handed to the Clock app (exact with the screen off) and shown from its notification.

## 4. Roadmap

### Done in 0.2.0
- Canvas + touch-window host (smooth morph, no window resizing)
- `AnimatedContent` morph with fixed per-mode sizes
- Pill centred on the camera at every size setting
- Quick system blips no longer become pages and expire while the island is open
- Screen recorder no longer duplicated as a "timer"
- Quick timers use the Clock app
- Gestures: swipe down opens, swipe up closes, sideways skips tracks, haptic tick on gestures
- Material You colours, a custom icon set, and a live sound/vibrate toggle

### Next (0.3)
- **Variable compact width** like iOS (wider for a timer and music, narrower for a single icon)
- **Minimal mode**: the second activity as a detached circle with its own tap and swipe
- **Live Updates reader**: map `ProgressStyle` segments and points (deliveries, rides) to a segmented bar
- **Full-screen detection** through accessibility window info, to hide over videos and games
- **Lock screen / AOD presence** (a compact pill above the clock)
- **Per-app compact layouts** (Maps: next turn + distance; Uber or food delivery: ETA)

### Later
- Stable release signing (a repo secret), so updates install over each other
- Landscape compact pill (as in iOS 27)
- On-device test pass: frame timing with `adb shell dumpsys gfxinfo app.dynaisland` on a Pixel 7 Pro
