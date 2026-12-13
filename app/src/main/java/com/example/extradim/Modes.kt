package com.example.extradim

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * System mode: writes Android's own Extra dim / Night light settings (needs WRITE_SECURE_SETTINGS via ADB).
 * Overlay mode: draws translucent layers over the screen (needs "Display over other apps").
 */
object Modes {
    private const val P_OVERLAY = "overlay_mode"

    fun hasSecure(c: Context) =
        c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun hasOverlay(c: Context) = Settings.canDrawOverlays(c)

    fun overlayPreferred(c: Context) = prefs(c).getBoolean(P_OVERLAY, false)

    fun useSecure(c: Context) = hasSecure(c) && (!overlayPreferred(c) || !hasOverlay(c))

    fun useOverlay(c: Context) = !useSecure(c) && hasOverlay(c)

    fun isUsable(c: Context) = useSecure(c) || useOverlay(c)

    fun setOverlayPreferred(c: Context, v: Boolean) {
        val app = c.applicationContext
        val dim = DimController.isActive(app)
        val warm = WarmController.isActive(app)
        if (dim) DimController.setActive(app, false)
        if (warm) WarmController.setActive(app, false)
        prefs(app).edit().putBoolean(P_OVERLAY, v).apply()
        if (dim) DimController.setActive(app, true)
        if (warm) WarmController.setActive(app, true)
    }
}
