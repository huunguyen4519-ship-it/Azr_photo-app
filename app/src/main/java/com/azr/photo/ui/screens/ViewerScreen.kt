package com.azr.photo.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.consume
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.azr.photo.data.VaultItem
import com.azr.photo.data.VaultStorage
import com.azr.photo.ui.glass.AmbientBackground
import com.azr.photo.ui.glass.glassPanel
import com.azr.photo.ui.theme.CrimsonAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Xem ảnh toàn màn hình. Vuốt xuống để đóng; ảnh thu nhỏ dần theo lực kéo.
 * Nền ambient được nhuộm theo màu chủ đạo của chính ảnh đang xem.
 */
@Composable
fun ViewerScreen(storage: VaultStorage, item: VaultItem, onClose: () -> Unit) {
    val context = LocalContext.current
    var bytes by remember(item.uri) { mutableStateOf<ByteArray?>(null) }
    var tint by remember(item.uri) { mutableStateOf(CrimsonAccent) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val appear = remember { Animatable(0.92f) }

    LaunchedEffect(item.uri) {
        appear.animateTo(1f, tween(durationMillis = 280))
    }

    LaunchedEffect(item.uri) {
        val loaded = withContext(Dispatchers.IO) { runCatching { storage.read(item.uri) }.getOrNull() }
        bytes = loaded
        if (loaded != null) {
            tint = withContext(Dispatchers.IO) { dominantColor(loaded) }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(tint = tint)

        bytes?.let { data ->
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(data)
                    .memoryCacheKey("full:${item.uri}")
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val shrink = 1f - (dragY / 2000f).coerceIn(0f, 0.2f)
                        val scale = appear.value * shrink
                        translationY = dragY
                        scaleX = scale
                        scaleY = scale
                    }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragY > 240f) onClose()
                                dragY = 0f
                            },
                            onDragCancel = { dragY = 0f },
                            onVerticalDrag = { change, amount ->
                                change.consume()
                                dragY = max(0f, dragY + amount)
                            }
                        )
                    }
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(12.dp)
                .glassPanel(RoundedCornerShape(50))
                .clickable(onClick = onClose)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text("Đóng", color = Color.White)
        }
    }
}

/** Lấy màu chủ đạo từ ảnh đã giải mã, decode ở mẫu nhỏ để tiết kiệm RAM. */
private fun dominantColor(bytes: ByteArray): Color {
    val fallback = 0xFF9E1B32.toInt()
    val options = BitmapFactory.Options().apply { inSampleSize = 8 }
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return Color(fallback)
    val argb = Palette.from(bitmap).generate().getDominantColor(fallback)
    bitmap.recycle()
    return Color(argb)
}
