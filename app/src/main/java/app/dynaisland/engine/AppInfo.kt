package app.dynaisland.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.drawable.toBitmap

data class InstalledApp(val pkg: String, val label: String)

/** App labels and icons, cached. */
object AppInfo {
    private val labels = HashMap<String, String>()
    private val icons = HashMap<String, Bitmap?>()

    fun label(ctx: Context, pkg: String): String = labels.getOrPut(pkg) {
        try {
            val pm = ctx.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Throwable) {
            pkg
        }
    }

    fun icon(ctx: Context, pkg: String, px: Int = 96): Bitmap? = icons.getOrPut(pkg) {
        try {
            ctx.packageManager.getApplicationIcon(pkg).toBitmap(px, px)
        } catch (_: Throwable) {
            null
        }
    }

    fun launchable(ctx: Context): List<InstalledApp> {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(i, 0)
            .map { InstalledApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .distinctBy { it.pkg }
            .filter { it.pkg != ctx.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun homePackages(ctx: Context): Set<String> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return ctx.packageManager.queryIntentActivities(i, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.packageName }.toSet()
    }

    fun launch(ctx: Context, pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try { ctx.startActivity(i); true } catch (_: Throwable) { false }
    }

    /** Pick a vivid colour from artwork (averages the most saturated pixels). */
    fun dominantColor(bmp: Bitmap?): Int {
        if (bmp == null) return 0
        return try {
            val small = Bitmap.createScaledBitmap(bmp, 24, 24, true)
            var r = 0f; var g = 0f; var b = 0f; var wsum = 0f
            val hsv = FloatArray(3)
            for (x in 0 until 24) for (y in 0 until 24) {
                val c = small.getPixel(x, y)
                Color.colorToHSV(c, hsv)
                val w = hsv[1] * hsv[2] + 0.02f
                r += Color.red(c) * w; g += Color.green(c) * w; b += Color.blue(c) * w; wsum += w
            }
            if (wsum == 0f) return 0
            val out = Color.rgb((r / wsum).toInt(), (g / wsum).toInt(), (b / wsum).toInt())
            Color.colorToHSV(out, hsv)
            hsv[1] = hsv[1].coerceAtLeast(0.45f)
            hsv[2] = hsv[2].coerceIn(0.75f, 1f)
            Color.HSVToColor(hsv)
        } catch (_: Throwable) {
            0
        }
    }
}
