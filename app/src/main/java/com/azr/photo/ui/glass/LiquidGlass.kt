package com.azr.photo.ui.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val GlassCornerRadius: Dp = 28.dp
val GlassShape: Shape = RoundedCornerShape(GlassCornerRadius)

private val GlassTint = Color(0xFF1A1A22)
private val GlassSpecular = Color.White.copy(alpha = 0.14f)

/**
 * Tấm kính mờ: nền #1A1A22 với độ trong suốt 18%–24%, viền sáng 0.5dp mô phỏng phản quang.
 * Không dùng blur ở đây vì tấm kính thường nằm trên lưới cuộn; blur được áp dụng ở nền ambient.
 */
fun Modifier.glassPanel(shape: Shape = GlassShape): Modifier = this
    .clip(shape)
    .background(
        Brush.verticalGradient(
            listOf(
                GlassTint.copy(alpha = 0.24f),
                GlassTint.copy(alpha = 0.18f)
            )
        )
    )
    .border(0.5.dp, GlassSpecular, shape)

/**
 * Nền gần như đặc dùng cho hộp thoại và ô nhập, để chữ luôn đọc được trên mọi ảnh phía sau.
 */
fun Modifier.solidGlass(shape: Shape = GlassShape): Modifier = this
    .clip(shape)
    .background(Color(0xF01A1A22))
    .border(0.5.dp, GlassSpecular, shape)

/**
 * Làm mờ phần nội dung bên trong bằng RenderEffect trên Android 12 (API 31) trở lên.
 * Với máy cũ hơn, phần này không làm gì; nền vẫn có gradient trong suốt nên giao diện vẫn đúng.
 */
fun Modifier.blurLayer(radius: Dp): Modifier =
    if (Build.VERSION.SDK_INT >= 31) {
        this.graphicsLayer {
            renderEffect = BlurEffect(radius.toPx(), radius.toPx(), TileMode.Clamp)
        }
    } else {
        this
    }
