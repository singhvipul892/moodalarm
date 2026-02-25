package com.moodalarm.service

import android.app.*
import android.content.Intent
import android.media.AudioTrack
import android.os.*
import androidx.core.app.NotificationCompat
import com.moodalarm.R
import com.moodalarm.alarm.AlarmScheduler
import com.moodalarm.audio.AudioFocusManager
import com.moodalarm.audio.SynthState
import com.moodalarm.audio.ToneSynthesizer
import com.moodalarm.data.db.AlarmDatabase
import com.moodalarm.data.model.Alarm
import com.moodalarm.ui.RingingActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import java.util.Calendar
import javax.inject.Inject

@AndroidEntryPoint
class AlarmService : Service() {

    @Inject lateinit var audioFocusManager: AudioFocusManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var audioTrack: AudioTrack? = null
    private var synthesisJob: Job? = null
    private var currentAlarm: Alarm? = null
    private val buffer = ShortArray(4096)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val alarmId = intent?.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L) ?: -1L

        when (action) {
            ACTION_DISMISS -> { dismiss(); return START_NOT_STICKY }
            ACTION_SNOOZE  -> {
                serviceScope.launch(Dispatchers.IO) { snooze(alarmId) }
                return START_NOT_STICKY
            }
        }

        // New alarm trigger
        if (alarmId == -1L) { stopSelf(); return START_NOT_STICKY }

        serviceScope.launch(Dispatchers.IO) {
            val alarm = AlarmDatabase.getInstance(this@AlarmService).alarmDao().getById(alarmId)
                ?: run { stopSelf(); return@launch }

            currentAlarm = alarm
            withContext(Dispatchers.Main) { startForegroundWithNotification(alarm) }
            audioFocusManager.requestFocus()
            startAudio(alarm)
        }

        return START_STICKY
    }

    private fun startForegroundWithNotification(alarm: Alarm) {
        val ringingIntent = Intent(this, RingingActivity::class.java).apply {
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarm.id)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION
        }
        val fullScreenPi = PendingIntent.getActivity(
            this, alarm.id.toInt(), ringingIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissPi = PendingIntent.getService(
            this, (alarm.id + 1).toInt(),
            Intent(this, AlarmService::class.java).apply {
                action = ACTION_DISMISS
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarm.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(alarm.label.ifBlank { "Alarm" })
            .setContentText("${alarm.timeString} · ${alarm.mood.displayName} ${alarm.mood.icon}")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(fullScreenPi, true)
            .addAction(0, "Dismiss", dismissPi)
            .setOngoing(true)
            .setAutoCancel(false)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startAudio(alarm: Alarm) {
        val vol = alarm.volume / 100f
        val track = ToneSynthesizer.createAudioTrack(vol)
        audioTrack = track
        track.play()

        val state = SynthState()
        synthesisJob = serviceScope.launch(Dispatchers.Default) {
            // High priority audio thread
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO)
            while (isActive) {
                ToneSynthesizer.fillBuffer(buffer, buffer.size, alarm.mood, vol, state)
                val written = track.write(buffer, 0, buffer.size)
                if (written < 0) break  // AudioTrack error
            }
        }
    }

    private fun dismiss() {
        synthesisJob?.cancel()
        audioTrack?.run { stop(); release() }
        audioTrack = null
        audioFocusManager.abandonFocus()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private suspend fun snooze(alarmId: Long) {
        val alarm = currentAlarm
            ?: AlarmDatabase.getInstance(this).alarmDao().getById(alarmId)
            ?: run { dismiss(); return }

        if (alarm.snoozeMinutes > 0) {
            val now = Calendar.getInstance()
            now.add(Calendar.MINUTE, alarm.snoozeMinutes)
            val snoozeAlarm = alarm.copy(
                id = System.currentTimeMillis(),
                timeHour = now.get(Calendar.HOUR_OF_DAY),
                timeMinute = now.get(Calendar.MINUTE),
                label = alarm.label.ifBlank { "Alarm" } + " (Snooze)",
                days = emptyList(),
                enabled = true
            )
            AlarmDatabase.getInstance(this).alarmDao().insert(snoozeAlarm)
            AlarmScheduler(this).schedule(snoozeAlarm)
        }
        dismiss()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        audioTrack?.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Alarm",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "MoodAlarm notifications"
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "moodalarm_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_DISMISS = "com.moodalarm.ACTION_DISMISS"
        const val ACTION_SNOOZE  = "com.moodalarm.ACTION_SNOOZE"
    }
}
