package com.azr.photo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val GraphiteBase = Color(0xFF0D0D11)
val GlassPanel = Color(0xFF1A1A22)
val CrimsonAccent = Color(0xFF9E1B32)
val CrimsonLight = Color(0xFFC83E56)
val GlassBorder = Color.White.copy(alpha = 0.14f)

private val AzrDarkColors = darkColorScheme(
    primary = CrimsonLight,
    onPrimary = Color.White,
    primaryContainer = CrimsonAccent,
    onPrimaryContainer = Color.White,
    secondary = CrimsonAccent,
    onSecondary = Color.White,
    background = GraphiteBase,
    onBackground = Color.White,
    surface = GlassPanel,
    onSurface = Color.White,
    surfaceVariant = GlassPanel,
    onSurfaceVariant = Color(0xFFB8B8C4),
    outline = GlassBorder
)

@Composable
fun AzrPhotoTheme(content: @Composable () -> Unit) {
    // Ứng dụng luôn dùng nền graphite tối, bất kể cài đặt hệ thống.
    MaterialTheme(
        colorScheme = AzrDarkColors,
        content = content
    )
}
