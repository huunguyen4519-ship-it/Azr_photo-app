package com.azr.photo.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.azr.photo.ui.glass.glassPanel
import com.azr.photo.ui.theme.CrimsonLight

/**
 * Bàn phím PIN với thứ tự số ngẫu nhiên, đổi sau mỗi lần nhập để tránh bị nhìn trộm vị trí ngón tay.
 */
@Composable
fun PinPad(
    title: String,
    subtitle: String,
    error: String?,
    onSubmit: (String) -> Unit,
    minLength: Int = 4,
    footer: @Composable () -> Unit = {}
) {
    var pin by remember { mutableStateOf("") }
    var digits by remember { mutableStateOf((0..9).shuffled()) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = Color(0xFFB8B8C4), textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(8) { index ->
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(
                            if (index < pin.length) CrimsonLight else Color.White.copy(alpha = 0.2f)
                        )
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(error ?: " ", color = CrimsonLight)
        Spacer(Modifier.height(16.dp))

        digits.take(9).chunked(3).forEach { row ->
            Row {
                row.forEach { digit ->
                    KeyButton(digit.toString()) { if (pin.length < 8) pin += digit.toString() }
                }
            }
        }
        Row {
            KeyButton("⌫") { pin = pin.dropLast(1) }
            KeyButton(digits[9].toString()) { if (pin.length < 8) pin += digits[9].toString() }
            KeyButton("✓") {
                if (pin.length >= minLength) {
                    val submitted = pin
                    pin = ""
                    digits = (0..9).shuffled()
                    onSubmit(submitted)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        footer()
    }
}

@Composable
private fun KeyButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(6.dp)
            .size(72.dp)
            .glassPanel(RoundedCornerShape(28.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.headlineSmall, color = Color.White)
    }
}
