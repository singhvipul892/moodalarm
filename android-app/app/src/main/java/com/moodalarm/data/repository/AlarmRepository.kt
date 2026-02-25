package com.moodalarm.data.repository

import com.moodalarm.alarm.AlarmScheduler
import com.moodalarm.data.db.AlarmDao
import com.moodalarm.data.model.Alarm
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmRepository @Inject constructor(
    private val dao: AlarmDao,
    private val scheduler: AlarmScheduler
) {
    val alarms: Flow<List<Alarm>> = dao.getAllAlarms()

    suspend fun saveAlarm(alarm: Alarm) {
        dao.insert(alarm)
        if (alarm.enabled) scheduler.schedule(alarm)
    }

    suspend fun deleteAlarm(alarm: Alarm) {
        dao.delete(alarm)
        scheduler.cancel(alarm.id)
    }

    suspend fun toggleAlarm(alarm: Alarm, enabled: Boolean) {
        val updated = alarm.copy(enabled = enabled)
        dao.update(updated)
        if (enabled) scheduler.schedule(updated) else scheduler.cancel(alarm.id)
    }

    suspend fun getById(id: Long): Alarm? = dao.getById(id)

    suspend fun getAllEnabled(): List<Alarm> = dao.getAllEnabledAlarms()
}
