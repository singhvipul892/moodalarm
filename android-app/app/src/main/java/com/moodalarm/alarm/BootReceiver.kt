package com.moodalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.moodalarm.data.db.AlarmDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) return

        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val alarms = AlarmDatabase.getInstance(context)
                    .alarmDao()
                    .getAllEnabledAlarms()
                val scheduler = AlarmScheduler(context)
                alarms.forEach { scheduler.schedule(it) }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
