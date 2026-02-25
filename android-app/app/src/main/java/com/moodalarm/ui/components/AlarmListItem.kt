package com.moodalarm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moodalarm.data.model.Alarm
import com.moodalarm.ui.theme.*

@Composable
fun AlarmListItem(
    alarm: Alarm,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val moodItem = moodItemFor(alarm.mood)
    val shape = RoundedCornerShape(16.dp)
    val metaText = "${alarm.mood.displayName} · ${alarm.daysString} · Vol ${alarm.volume}% · " +
            if (alarm.snoozeMinutes > 0) "Snooze ${alarm.snoozeMinutes}m" else "No snooze"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NavySurface)
            .border(1.dp, OutlineFaint, shape)
    ) {
        // Left colour accent bar
        Box(
            modifier = Modifier
                .width(4.dp)
                .matchParentSize()
                .background(
                    moodItem.color,
                    RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)
                )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 16.dp, end = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(alarm.mood.icon, fontSize = 22.sp)
            Text(
                text = alarm.timeString,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = if (alarm.enabled) TextPrimary else TextSecondary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(alarm.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Text(metaText, fontSize = 11.sp, color = TextSecondary)
            }
            Switch(
                checked = alarm.enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TextPrimary,
                    checkedTrackColor = Accent
                )
            )
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Delete", tint = TextSecondary)
            }
        }
    }
}
