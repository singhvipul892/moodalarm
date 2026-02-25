package com.moodalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.moodalarm.data.db.AlarmDatabase
import com.moodalarm.service.AlarmService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
        if (alarmId == -1L) return

        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AlarmDatabase.getInstance(context)
                val alarm = db.alarmDao().getById(alarmId) ?: return@launch

                if (!alarm.enabled) return@launch

                // Reschedule repeating alarm BEFORE starting service
                if (alarm.days.isNotEmpty()) {
                    AlarmScheduler(context).schedule(alarm)
                } else {
                    // One-time: disable after firing
                    db.alarmDao().update(alarm.copy(enabled = false))
                }

                // Launch foreground service for audio + ringing UI
                val serviceIntent = Intent(context, AlarmService::class.java).apply {
                    putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
