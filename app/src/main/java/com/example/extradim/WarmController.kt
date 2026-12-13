package com.example.extradim

import android.content.Context
import android.provider.Settings

object WarmController {
    private const val P_LEVEL = "warm_level"
    private const val P_ON = "warm_on"
    private const val P_SCHED = "sched_on"
    private const val P_START = "sched_start"
    private const val P_END = "sched_end"

    private const val N_ACTIVE = "night_display_activated"
    private const val N_TEMP = "night_display_color_temperature"
    private const val N_AUTO = "night_display_auto_mode"

    fun level(c: Context) = prefs(c).getInt(P_LEVEL, 50)

    fun isActive(c: Context): Boolean = prefs(c).getBoolean(P_ON, false)

    // 0% = 4082 K (slightly warm), 100% = 1700 K (very warm; the system may clamp this to its own minimum)
    private fun kelvin(c: Context) = 4082 - level(c) * (4082 - 1700) / 100

    // Orange-to-red tint for overlay mode: stronger and redder as the slider goes up
    fun overlayColor(c: Context): Int {
        val f = level(c) / 100f
        val a = 0.06f + f * 0.50f
        val g = (140 - f * 90).toInt()
        return ((a * 255).toInt() shl 24) or (255 shl 16) or (g shl 8)
    }

    fun setActive(c: Context, on: Boolean): Boolean {
        val app = c.applicationContext
        if (Modes.useSecure(app)) {
            return try {
                val cr = app.contentResolver
                if (on) {
                    Settings.Secure.putInt(cr, N_AUTO, 0)
                    Settings.Secure.putInt(cr, N_TEMP, kelvin(app))
                }
                Settings.Secure.putInt(cr, N_ACTIVE, if (on) 1 else 0)
                prefs(app).edit().putBoolean(P_ON, on).apply()
                true
            } catch (e: Exception) {
                false
            }
        }
        if (Modes.useOverlay(app)) {
            prefs(app).edit().putBoolean(P_ON, on).apply()
            OverlayService.sync(app)
            return true
        }
        return false
    }

    fun setLevel(c: Context, value: Int) {
        val app = c.applicationContext
        prefs(app).edit().putInt(P_LEVEL, value.coerceIn(0, 100)).apply()
        if (!isActive(app)) return
        if (Modes.useSecure(app)) {
            try {
                Settings.Secure.putInt(app.contentResolver, N_TEMP, kelvin(app))
            } catch (_: Exception) {
            }
        } else if (Modes.useOverlay(app)) {
            OverlayService.sync(app)
        }
    }

    fun scheduleEnabled(c: Context) = prefs(c).getBoolean(P_SCHED, false)
    fun setScheduleEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean(P_SCHED, v).apply()

    fun start(c: Context) = prefs(c).getInt(P_START, 22 * 60)
    fun end(c: Context) = prefs(c).getInt(P_END, 7 * 60)
    fun setStart(c: Context, m: Int) = prefs(c).edit().putInt(P_START, m).apply()
    fun setEnd(c: Context, m: Int) = prefs(c).edit().putInt(P_END, m).apply()
}
