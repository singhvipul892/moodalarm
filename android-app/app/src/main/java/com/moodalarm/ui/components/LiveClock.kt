package com.moodalarm.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.moodalarm.ui.theme.Accent
import com.moodalarm.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import java.util.Calendar

@Composable
fun LiveClock(modifier: Modifier = Modifier) {
    var time by remember { mutableStateOf("--:--:--") }

    LaunchedEffect(Unit) {
        while (true) {
            val c = Calendar.getInstance()
            time = "%02d:%02d:%02d".format(
                c.get(Calendar.HOUR_OF_DAY),
                c.get(Calendar.MINUTE),
                c.get(Calendar.SECOND)
            )
            delay(1000L)
        }
    }

    Text(
        text = time,
        fontSize = 48.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        color = TextPrimary,
        textAlign = TextAlign.Center,
        style = androidx.compose.ui.text.TextStyle(
            shadow = Shadow(
                color = Accent.copy(alpha = 0.4f),
                offset = Offset(0f, 0f),
                blurRadius = 30f
            )
        ),
        modifier = modifier.fillMaxWidth()
    )
}
