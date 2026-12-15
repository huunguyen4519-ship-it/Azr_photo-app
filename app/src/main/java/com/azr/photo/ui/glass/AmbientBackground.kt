package com.azr.photo.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.azr.photo.ui.theme.CrimsonAccent
import com.azr.photo.ui.theme.GraphiteBase
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Nền mesh chuyển động, nhuộm theo màu chủ đạo của ảnh đang xem.
 * Lớp màu được làm mờ, nên toàn bộ kính phía trên nhận được ánh màu mềm.
 */
@Composable
fun AmbientBackground(tint: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "ambient")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val animatedTint by animateColorAsState(
        targetValue = tint,
        animationSpec = tween(durationMillis = 800),
        label = "tint"
    )

    Box(modifier = modifier.fillMaxSize().background(GraphiteBase)) {
        Canvas(modifier = Modifier.fillMaxSize().blurLayer(radius = 90.dp)) {
            val w = size.width
            val h = size.height
            val angle = phase * 2f * PI.toFloat()

            val primaryCenter = Offset(
                x = w * (0.30f + 0.15f * cos(angle)),
                y = h * (0.25f + 0.10f * sin(angle))
            )
            val secondaryCenter = Offset(
                x = w * (0.75f - 0.12f * cos(angle)),
                y = h * (0.70f - 0.12f * sin(angle))
            )

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(animatedTint.copy(alpha = 0.55f), Color.Transparent),
                    center = primaryCenter,
                    radius = w * 0.75f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(CrimsonAccent.copy(alpha = 0.40f), Color.Transparent),
                    center = secondaryCenter,
                    radius = w * 0.65f
                )
            )
        }
    }
}
