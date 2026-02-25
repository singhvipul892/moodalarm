package com.moodalarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.moodalarm.data.model.Alarm
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun schedule(alarm: Alarm) {
        val triggerAt = nextTriggerMillis(alarm) ?: return
        val pendingIntent = buildPendingIntent(alarm.id) ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            // Permission not granted — caller should redirect user to settings
            return
        }

        alarmManager.setAlarmClock(
            AlarmManager.AlarmClockInfo(triggerAt, pendingIntent),
            pendingIntent
        )
    }

    fun cancel(alarmId: Long) {
        val pendingIntent = buildPendingIntent(alarmId, noCreate = true) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun canScheduleExact(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true
    }

    private fun buildPendingIntent(alarmId: Long, noCreate: Boolean = false): PendingIntent? {
        val intent = Intent(context, AlarmBroadcastReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_ID, alarmId)
        }
        val flags = (if (noCreate) PendingIntent.FLAG_NO_CREATE else PendingIntent.FLAG_UPDATE_CURRENT) or
                PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, alarmId.toInt(), intent, flags)
    }

    fun nextTriggerMillis(alarm: Alarm): Long? {
        val now = Calendar.getInstance()
        val candidate = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, alarm.timeHour)
            set(Calendar.MINUTE, alarm.timeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // If time already passed today, start search from tomorrow
        if (candidate.timeInMillis <= now.timeInMillis) {
            candidate.add(Calendar.DAY_OF_YEAR, 1)
        }

        if (alarm.days.isEmpty()) return candidate.timeInMillis

        // Find nearest matching day of week (0=Sun..6=Sat)
        for (offset in 0..7) {
            val dow = ((candidate.get(Calendar.DAY_OF_WEEK) - 1) + offset) % 7
            if (alarm.days.contains(dow)) {
                if (offset > 0) candidate.add(Calendar.DAY_OF_YEAR, offset)
                return candidate.timeInMillis
            }
        }
        return null
    }

    companion object {
        const val EXTRA_ALARM_ID = "alarm_id"
    }
}
