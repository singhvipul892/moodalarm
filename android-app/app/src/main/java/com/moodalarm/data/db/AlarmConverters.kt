package com.moodalarm.data.db

import androidx.room.TypeConverter
import com.moodalarm.data.model.Mood

class AlarmConverters {
    @TypeConverter
    fun fromMood(mood: Mood): String = mood.name

    @TypeConverter
    fun toMood(name: String): Mood = Mood.valueOf(name)

    @TypeConverter
    fun fromDays(days: List<Int>): String = days.joinToString(",")

    @TypeConverter
    fun toDays(s: String): List<Int> =
        if (s.isBlank()) emptyList() else s.split(",").map { it.toInt() }
}
