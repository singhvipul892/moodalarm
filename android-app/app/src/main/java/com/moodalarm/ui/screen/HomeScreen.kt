package com.moodalarm.ui.screen

import android.app.AlarmManager
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.moodalarm.data.model.Alarm
import com.moodalarm.data.model.Mood
import com.moodalarm.ui.components.*
import com.moodalarm.ui.theme.*
import com.moodalarm.ui.viewmodel.HomeViewModel

@Composable
fun HomeScreen(viewModel: HomeViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val alarms by viewModel.alarms.collectAsState(initial = emptyList())
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "MoodAlarm",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    style = LocalTextStyle.current.copy(
                        brush = Brush.linearGradient(listOf(Accent, AccentPurple))
                    )
                )
                Text("Alarms that match how you feel", fontSize = 13.sp, color = TextSecondary)
            }
        }

        // Live Clock
        item { LiveClock(modifier = Modifier.padding(vertical = 8.dp)) }

        // Time picker card
        item {
            SectionCard(title = "SET TIME") {
                val timeLabel = "%02d:%02d".format(uiState.selectedHour, uiState.selectedMinute)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NavySurface2)
                        .border(1.dp, OutlineFaint, RoundedCornerShape(12.dp))
                        .clickable {
                            TimePickerDialog(
                                context,
                                { _, h, m -> viewModel.onTimeSelected(h, m) },
                                uiState.selectedHour,
                                uiState.selectedMinute,
                                true
                            ).show()
                        }
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                ) {
                    Text(
                        timeLabel,
                        fontSize = 32.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Label
        item {
            SectionCard(title = "LABEL") {
                OutlinedTextField(
                    value = uiState.label,
                    onValueChange = viewModel::onLabelChanged,
                    placeholder = { Text("Wake up, Morning run, Meditation…", color = TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = OutlineFaint,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = Accent
                    )
                )
            }
        }

        // Mood grid
        item {
            SectionCard(title = "MOOD & TONE") {
                MoodGrid(
                    selected = uiState.selectedMood,
                    onSelect = viewModel::onMoodSelected
                )
                Spacer(Modifier.height(10.dp))
                PreviewButton(mood = uiState.selectedMood, volume = uiState.volume)
            }
        }

        // Days
        item {
            SectionCard(title = "REPEAT") {
                val dayLabels = listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dayLabels.forEachIndexed { index, label ->
                        val selected = uiState.selectedDays.contains(index)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) Accent.copy(alpha = 0.12f) else NavySurface2)
                                .border(2.dp, if (selected) Accent else OutlineFaint, RoundedCornerShape(8.dp))
                                .clickable { viewModel.onDayToggled(index) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                fontSize = 12.sp,
                                color = if (selected) Accent else TextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Volume
        item {
            SectionCard(title = "VOLUME") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("🔈", fontSize = 18.sp)
                    Slider(
                        value = uiState.volume.toFloat(),
                        onValueChange = { viewModel.onVolumeChanged(it.toInt()) },
                        valueRange = 0f..100f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent)
                    )
                    Text("🔊", fontSize = 18.sp)
                    Text("${uiState.volume}%", fontSize = 13.sp, color = TextSecondary, modifier = Modifier.width(36.dp))
                }
            }
        }

        // Snooze
        item {
            SectionCard(title = "SNOOZE DURATION") {
                val options = listOf(0 to "Off", 5 to "5 min", 10 to "10 min", 15 to "15 min")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { (minutes, label) ->
                        val selected = uiState.snoozeMinutes == minutes
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) Accent.copy(alpha = 0.12f) else NavySurface2)
                                .border(2.dp, if (selected) Accent else OutlineFaint, RoundedCornerShape(8.dp))
                                .clickable { viewModel.onSnoozeSelected(minutes) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontSize = 12.sp, color = if (selected) Accent else TextSecondary)
                        }
                    }
                }
            }
        }

        // Add Alarm button
        item {
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val am = context.getSystemService(AlarmManager::class.java)
                        if (!am.canScheduleExactAlarms()) {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                            )
                            return@Button
                        }
                    }
                    viewModel.addAlarm()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("+ Add Alarm", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Alarm list header
        item {
            Text(
                "YOUR ALARMS",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        if (alarms.isEmpty()) {
            item {
                Text(
                    "No alarms yet. Add one above.",
                    color = TextSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            items(alarms, key = { it.id }) { alarm ->
                AlarmListItem(
                    alarm = alarm,
                    onToggle = { viewModel.toggleAlarm(alarm, it) },
                    onDelete = { viewModel.deleteAlarm(alarm) }
                )
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NavySurface)
            .border(1.dp, OutlineFaint, RoundedCornerShape(16.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall)
        content()
    }
}
