package com.example.extradim

import android.content.Context
import android.provider.Settings

object DimController {
    private const val P_LEVEL = "level"
    private const val P_ON = "on"

    private const val S_ACTIVE = "reduce_bright_colors_activated"
    private const val S_LEVEL = "reduce_bright_colors_level"
    private const val S_PERSIST = "reduce_bright_colors_persist_across_reboots"

    fun level(c: Context) = prefs(c).getInt(P_LEVEL, 60)

    fun overlayAlpha(c: Context): Float = 0.05f + level(c) / 100f * 0.75f // max 0.8

    // Tracked by us: apps can't read the system setting back.
    fun isActive(c: Context): Boolean = prefs(c).getBoolean(P_ON, false)

    fun setActive(c: Context, on: Boolean): Boolean {
        val app = c.applicationContext
        if (Modes.useSecure(app)) {
            return try {
                val cr = app.contentResolver
                if (on) {
                    Settings.Secure.putInt(cr, S_LEVEL, level(app))
                    Settings.Secure.putInt(cr, S_PERSIST, 1)
                }
                Settings.Secure.putInt(cr, S_ACTIVE, if (on) 1 else 0)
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
                Settings.Secure.putInt(app.contentResolver, S_LEVEL, level(app))
            } catch (_: Exception) {
            }
        } else if (Modes.useOverlay(app)) {
            OverlayService.sync(app)
        }
    }
}
