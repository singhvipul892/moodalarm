package com.moodalarm.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moodalarm.alarm.AlarmScheduler
import com.moodalarm.service.AlarmService
import com.moodalarm.ui.components.moodItemFor
import com.moodalarm.ui.theme.*
import com.moodalarm.ui.viewmodel.RingingViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class RingingActivity : ComponentActivity() {

    private val viewModel: RingingViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Show over lock screen and turn on display
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
        viewModel.loadAlarm(alarmId)

        setContent {
            MoodAlarmTheme {
                RingingScreen(
                    viewModel = viewModel,
                    onDismiss = {
                        sendAction(AlarmService.ACTION_DISMISS, alarmId)
                        finish()
                    },
                    onSnooze = {
                        sendAction(AlarmService.ACTION_SNOOZE, alarmId)
                        finish()
                    }
                )
            }
        }
    }

    private fun sendAction(action: String, alarmId: Long) {
        startService(Intent(this, AlarmService::class.java).apply {
            this.action = action
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
        })
    }
}

@Composable
private fun RingingScreen(
    viewModel: RingingViewModel,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit
) {
    val alarm by viewModel.alarm.collectAsState()

    val scale by animateFloatAsState(
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            // Pulsing mood icon
            Text(
                text = alarm?.mood?.icon ?: "🔔",
                fontSize = 80.sp,
                modifier = Modifier.scale(scale)
            )

            // Alarm time
            Text(
                text = alarm?.timeString ?: "--:--",
                fontSize = 64.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 4.sp,
                color = TextPrimary
            )

            // Label
            Text(
                text = alarm?.label ?: "Alarm",
                fontSize = 20.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            // Mood badge
            alarm?.let { a ->
                val mi = moodItemFor(a.mood)
                Box(
                    modifier = Modifier
                        .background(Accent.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text("${mi.mood.icon} ${mi.mood.displayName} tone", color = Accent, fontSize = 14.sp)
                }
            }

            Spacer(Modifier.height(12.dp))

            // Action buttons
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if ((alarm?.snoozeMinutes ?: 0) > 0) {
                    OutlinedButton(
                        onClick = onSnooze,
                        shape = CircleShape,
                        modifier = Modifier.height(52.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                        border = androidx.compose.foundation.BorderStroke(1.dp, OutlineFaint)
                    ) {
                        Text("💤 Snooze", fontSize = 15.sp)
                    }
                }
                Button(
                    onClick = onDismiss,
                    shape = CircleShape,
                    modifier = Modifier.height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) {
                    Text("Dismiss", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
