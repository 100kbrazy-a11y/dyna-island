# Integrating with Dyna Island

Any app can put a live activity in the island with a plain broadcast. No SDK needed.

## 1. Declare the permission

```xml
<uses-permission android:name="app.dynaisland.permission.POST" />
```

It is a normal-level permission, so it is granted automatically at install. Users can switch the whole API off in *Settings → Integrations → Allow other apps to post*.

## 2. Post an activity

```kotlin
val i = Intent("app.dynaisland.action.POST").apply {
    setPackage("app.dynaisland")
    putExtra("package", context.packageName)   // who you are (shows your app name + icon)
    putExtra("id", "export-42")                // unique per activity, reuse it to update
    putExtra("title", "Exporting song")
    putExtra("text", "Opus · 3 of 12")
    putExtra("glyph", "📦")                    // emoji shown when there is no icon
    putExtra("progress", 0.25f)                // 0..1, omit for none
    putExtra("accent", 0xFFBF5AF2.toInt())     // optional colour
    putExtra("duration_ms", 0L)                // >0 = peek then disappear, 0 = stays until cancelled
    putExtra("alert", false)                   // true = expands immediately (use sparingly)
    putExtra("content_intent", pendingIntent)  // optional: opened when the user taps it
    putExtra("action1_label", "Cancel")        // up to 3 buttons: action1..3
    putExtra("action1_intent", cancelPendingIntent)
}
context.sendBroadcast(i)
```

Update by sending the same `id` again. Remove with:

```kotlin
context.sendBroadcast(Intent("app.dynaisland.action.CANCEL").setPackage("app.dynaisland")
    .putExtra("package", context.packageName).putExtra("id", "export-42"))
```

### Countdown

Add `putExtra("timer_end", System.currentTimeMillis() + 60_000)` and the island shows a live countdown.

## 3. Start a timer

```kotlin
context.sendBroadcast(Intent("app.dynaisland.action.TIMER").setPackage("app.dynaisland")
    .putExtra("duration_ms", 5 * 60_000L).putExtra("label", "Tea"))
```

## Music players need nothing

Anything that publishes an Android `MediaSession` (Strata Music, Spotify, YouTube Music, podcast apps…) appears automatically with artwork, seek bar and controls.

## Test from a computer

```bash
adb shell am broadcast -a app.dynaisland.action.POST -p app.dynaisland \
  --es id hello --es package com.example --es title "Hello" --es text "From adb" \
  --el duration_ms 5000
```

## Open the settings

`dynaisland://open` opens the Dyna Island settings.
