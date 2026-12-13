package com.example.extradim

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/** Turns night light on/off at the chosen times. Uses one alarm for the next boundary. */
object Scheduler {

    fun inWindow(nowMin: Int, start: Int, end: Int): Boolean = when {
        start == end -> false
        start < end -> nowMin in start until end
        else -> nowMin >= start || nowMin < end
    }

    /**
     * enforceOff = true (alarm/boot): also turn night light off outside the window.
     * enforceOff = false (user changed the schedule): only turn it on if we're inside the window.
     */
    fun apply(c: Context, enforceOff: Boolean = true) {
        val app = c.applicationContext
        if (!WarmController.scheduleEnabled(app)) {
            cancel(app)
            return
        }
        val now = Calendar.getInstance()
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val want = inWindow(nowMin, WarmController.start(app), WarmController.end(app))
        val active = WarmController.isActive(app)
        if (Modes.isUsable(app) && active != want && (want || enforceOff)) {
            WarmController.setActive(app, want)
        }
        scheduleNext(app)
    }

    fun cancel(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        am.cancel(pending(c))
    }

    private fun pending(c: Context): PendingIntent = PendingIntent.getBroadcast(
        c, 42, Intent(c, ScheduleReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun nextOccurrence(minuteOfDay: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
        cal.set(Calendar.MINUTE, minuteOfDay % 60)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    private fun scheduleNext(app: Context) {
        val start = WarmController.start(app)
        val end = WarmController.end(app)
        if (start == end) {
            cancel(app)
            return
        }
        val at = minOf(nextOccurrence(start), nextOccurrence(end))
        val am = app.getSystemService(AlarmManager::class.java)
        val pi = pending(app)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }
}
