package com.moodalarm.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import com.moodalarm.data.db.AlarmConverters

@Entity(tableName = "alarms")
@TypeConverters(AlarmConverters::class)
data class Alarm(
    @PrimaryKey val id: Long = System.currentTimeMillis(),
    val timeHour: Int,        // 0–23
    val timeMinute: Int,      // 0–59
    val label: String,
    val mood: Mood,
    val days: List<Int>,      // 0=Sun … 6=Sat; empty = one-time
    val volume: Int,          // 0–100
    val snoozeMinutes: Int,   // 0, 5, 10, or 15
    val enabled: Boolean
) {
    val timeString: String
        get() = "%02d:%02d".format(timeHour, timeMinute)

    val daysString: String
        get() = when {
            days.isEmpty() -> "Once"
            days.size == 7 -> "Every day"
            else -> days.map { DAY_NAMES[it] }.joinToString(", ")
        }

    companion object {
        val DAY_NAMES = listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")
    }
}
