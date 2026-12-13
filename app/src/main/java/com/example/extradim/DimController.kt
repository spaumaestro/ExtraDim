package com.example.extradim

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Two ways to dim:
 *  1. System mode: flips Android's own "Extra dim" (reduce bright colors) settings.
 *     Needs WRITE_SECURE_SETTINGS, granted once over ADB.
 *  2. Overlay mode: draws a translucent black layer over the screen.
 *     Needs the "Display over other apps" permission.
 */
object DimController {
    private const val PREFS = "extradim"
    private const val P_LEVEL = "level"
    private const val P_ON = "on"
    private const val P_OVERLAY = "overlay_mode"

    private const val S_ACTIVE = "reduce_bright_colors_activated"
    private const val S_LEVEL = "reduce_bright_colors_level"
    private const val S_PERSIST = "reduce_bright_colors_persist_across_reboots"

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun hasSecure(c: Context) =
        c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun hasOverlay(c: Context) = Settings.canDrawOverlays(c)

    fun overlayPreferred(c: Context) = prefs(c).getBoolean(P_OVERLAY, false)

    fun useSecure(c: Context) = hasSecure(c) && (!overlayPreferred(c) || !hasOverlay(c))

    fun useOverlay(c: Context) = !useSecure(c) && hasOverlay(c)

    fun isUsable(c: Context) = useSecure(c) || useOverlay(c)

    fun level(c: Context) = prefs(c).getInt(P_LEVEL, 60)

    fun overlayAlpha(c: Context): Float = 0.05f + level(c) / 100f * 0.75f // max 0.8

    fun isActive(c: Context): Boolean =
        if (useSecure(c)) Settings.Secure.getInt(c.contentResolver, S_ACTIVE, 0) == 1
        else prefs(c).getBoolean(P_ON, false)

    fun setOverlayPreferred(c: Context, v: Boolean) {
        val wasOn = isActive(c)
        if (wasOn) setActive(c, false)
        prefs(c).edit().putBoolean(P_OVERLAY, v).apply()
        if (wasOn) setActive(c, true)
    }

    /** Returns false if nothing could be done (missing permission). */
    fun setActive(c: Context, on: Boolean): Boolean {
        val app = c.applicationContext
        if (useSecure(app)) {
            return try {
                val cr = app.contentResolver
                if (on) {
                    Settings.Secure.putInt(cr, S_LEVEL, level(app))
                    Settings.Secure.putInt(cr, S_PERSIST, 1)
                }
                Settings.Secure.putInt(cr, S_ACTIVE, if (on) 1 else 0)
                true
            } catch (e: SecurityException) {
                false
            }
        }
        if (useOverlay(app)) {
            prefs(app).edit().putBoolean(P_ON, on).apply()
            val i = Intent(app, OverlayService::class.java)
            if (on) app.startForegroundService(i) else app.stopService(i)
            return true
        }
        return false
    }

    fun setLevel(c: Context, value: Int) {
        val app = c.applicationContext
        prefs(app).edit().putInt(P_LEVEL, value.coerceIn(0, 100)).apply()
        if (!isActive(app)) return
        if (useSecure(app)) {
            try {
                Settings.Secure.putInt(app.contentResolver, S_LEVEL, level(app))
            } catch (_: SecurityException) {
            }
        } else if (useOverlay(app)) {
            app.startForegroundService(Intent(app, OverlayService::class.java))
        }
    }
}
