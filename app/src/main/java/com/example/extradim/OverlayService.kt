package com.example.extradim

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.View
import android.view.WindowManager

/** Draws the dim layer and/or the warm layer when running in overlay mode. */
class OverlayService : Service() {
    private var dimView: View? = null
    private var warmView: View? = null
    private lateinit var wm: WindowManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        if (!needed(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        val dimColor = (DimController.overlayAlpha(this) * 255).toInt() shl 24
        dimView = update(dimView, DimController.isActive(this), dimColor)
        warmView = update(warmView, WarmController.isActive(this), WarmController.overlayColor(this))
        return START_STICKY
    }

    private fun update(existing: View?, show: Boolean, color: Int): View? {
        if (!show) {
            existing?.let { removeSafely(it) }
            return null
        }
        val v = existing ?: View(this).also { wm.addView(it, params()) }
        v.setBackgroundColor(color)
        return v
    }

    private fun params(): WindowManager.LayoutParams {
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        lp.title = "ExtraDim"
        return lp
    }

    private fun removeSafely(v: View) {
        try {
            wm.removeView(v)
        } catch (_: Exception) {
        }
    }

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Screen filters", NotificationManager.IMPORTANCE_MIN)
        )
        val parts = ArrayList<String>()
        if (DimController.isActive(this)) parts.add("Extra dim")
        if (WarmController.isActive(this)) parts.add("Night light")
        val title = if (parts.isEmpty()) "Screen filter" else parts.joinToString(" + ") + " on"
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_dim)
            .setContentTitle(title)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    override fun onDestroy() {
        dimView?.let { removeSafely(it) }
        warmView?.let { removeSafely(it) }
        dimView = null
        warmView = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "dim"

        fun needed(c: Context): Boolean =
            Modes.useOverlay(c) && (DimController.isActive(c) || WarmController.isActive(c))

        /** Starts, refreshes or stops the service to match the current state. */
        fun sync(c: Context) {
            val app = c.applicationContext
            val i = Intent(app, OverlayService::class.java)
            if (needed(app)) app.startForegroundService(i) else app.stopService(i)
        }
    }
}
