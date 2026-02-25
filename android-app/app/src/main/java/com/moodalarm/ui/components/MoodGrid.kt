package com.moodalarm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moodalarm.audio.AudioFocusManager
import com.moodalarm.audio.SynthState
import com.moodalarm.audio.ToneSynthesizer
import com.moodalarm.data.model.Mood
import com.moodalarm.ui.theme.*
import kotlinx.coroutines.*

data class MoodItem(
    val mood: Mood,
    val color: Color
)

val moodItems = listOf(
    MoodItem(Mood.CALM, MoodColorCalm),
    MoodItem(Mood.GENTLE, MoodColorGentle),
    MoodItem(Mood.NATURE, MoodColorNature),
    MoodItem(Mood.MEDITATION, MoodColorMeditation),
    MoodItem(Mood.ENERGETIC, MoodColorEnergetic),
    MoodItem(Mood.ALERT, MoodColorAlert),
)

fun moodItemFor(mood: Mood) = moodItems.first { it.mood == mood }

@Composable
fun MoodGrid(
    selected: Mood,
    onSelect: (Mood) -> Unit,
    modifier: Modifier = Modifier
) {
    // Two rows of 3 — avoids nested scrollable
    val rows = moodItems.chunked(3)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { item ->
                    MoodButton(
                        item = item,
                        isSelected = selected == item.mood,
                        onClick = { onSelect(item.mood) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MoodButton(
    item: MoodItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSelected) Accent else Color.Transparent
    val bg = if (isSelected) Accent.copy(alpha = 0.12f) else NavySurface2

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(2.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(item.mood.icon, fontSize = 28.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                item.mood.displayName,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (isSelected) Accent else TextSecondary,
                textAlign = TextAlign.Center
            )
            Text(
                item.mood.description,
                fontSize = 10.sp,
                color = TextSecondary.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
        }
    }
}

// ─── 5-second in-app tone preview ─────────────────────────────────────────────
@Composable
fun PreviewButton(mood: Mood, volume: Int) {
    var playing by remember { mutableStateOf(false) }
    var previewJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    androidx.compose.material3.OutlinedButton(
        onClick = {
            if (playing) {
                previewJob?.cancel()
                playing = false
            } else {
                playing = true
                previewJob = scope.launch(Dispatchers.Default) {
                    val track = ToneSynthesizer.createAudioTrack(volume / 100f)
                    val state = SynthState()
                    val buf = ShortArray(4096)
                    track.play()
                    val deadline = System.currentTimeMillis() + 5000L
                    try {
                        while (isActive && System.currentTimeMillis() < deadline) {
                            ToneSynthesizer.fillBuffer(buf, buf.size, mood, volume / 100f, state)
                            track.write(buf, 0, buf.size)
                        }
                    } finally {
                        track.stop(); track.release()
                        withContext(Dispatchers.Main) { playing = false }
                    }
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
            contentColor = if (playing) Accent else TextSecondary
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, if (playing) Accent else OutlineFaint
        )
    ) {
        Text(if (playing) "⏹  Stop preview" else "▶  Preview tone", fontSize = 14.sp)
    }
}
