package com.moodalarm.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moodalarm.data.model.Alarm
import com.moodalarm.data.model.Mood
import com.moodalarm.data.repository.AlarmRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

data class HomeUiState(
    val selectedHour: Int = run { val c = Calendar.getInstance(); c.add(Calendar.MINUTE, 1); c.get(Calendar.HOUR_OF_DAY) },
    val selectedMinute: Int = run { val c = Calendar.getInstance(); c.add(Calendar.MINUTE, 1); c.get(Calendar.MINUTE) },
    val label: String = "",
    val selectedMood: Mood = Mood.CALM,
    val selectedDays: Set<Int> = emptySet(),
    val volume: Int = 80,
    val snoozeMinutes: Int = 5,
    val previewingMood: Mood? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: AlarmRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val alarms = repository.alarms

    fun onTimeSelected(hour: Int, minute: Int) {
        _uiState.update { it.copy(selectedHour = hour, selectedMinute = minute) }
    }

    fun onLabelChanged(label: String) {
        _uiState.update { it.copy(label = label.take(40)) }
    }

    fun onMoodSelected(mood: Mood) {
        _uiState.update { it.copy(selectedMood = mood) }
    }

    fun onDayToggled(day: Int) {
        _uiState.update { state ->
            val days = state.selectedDays.toMutableSet()
            if (days.contains(day)) days.remove(day) else days.add(day)
            state.copy(selectedDays = days)
        }
    }

    fun onVolumeChanged(volume: Int) {
        _uiState.update { it.copy(volume = volume) }
    }

    fun onSnoozeSelected(minutes: Int) {
        _uiState.update { it.copy(snoozeMinutes = minutes) }
    }

    fun setPreviewingMood(mood: Mood?) {
        _uiState.update { it.copy(previewingMood = mood) }
    }

    fun addAlarm() {
        val s = _uiState.value
        val alarm = Alarm(
            timeHour      = s.selectedHour,
            timeMinute    = s.selectedMinute,
            label         = s.label.ifBlank { "Alarm" },
            mood          = s.selectedMood,
            days          = s.selectedDays.sorted(),
            volume        = s.volume,
            snoozeMinutes = s.snoozeMinutes,
            enabled       = true
        )
        viewModelScope.launch { repository.saveAlarm(alarm) }
        // Reset label & days only
        _uiState.update { it.copy(label = "", selectedDays = emptySet()) }
    }

    fun toggleAlarm(alarm: Alarm, enabled: Boolean) {
        viewModelScope.launch { repository.toggleAlarm(alarm, enabled) }
    }

    fun deleteAlarm(alarm: Alarm) {
        viewModelScope.launch { repository.deleteAlarm(alarm) }
    }
}
