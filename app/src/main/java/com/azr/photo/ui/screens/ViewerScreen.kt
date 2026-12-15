package com.azr.photo.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEvent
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
import kotlin.math.abs
import kotlin.math.max

/** Trạng thái phóng to và kéo của ảnh đang xem. */
private class GestureState {
    var scale by mutableFloatStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)
    var dragY by mutableFloatStateOf(0f)
}

/**
 * Xem ảnh toàn màn hình: vuốt ngang để chuyển ảnh, chụm để phóng to (1x–5x),
 * vuốt xuống khi chưa phóng to để đóng. Nền ambient đổi màu theo ảnh đang xem.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ViewerScreen(
    storage: VaultStorage,
    items: List<VaultItem>,
    startIndex: Int,
    onClose: () -> Unit,
    onEdit: (VaultItem) -> Unit
) {
    val pagerState = rememberPagerState(initialPage = startIndex, pageCount = { items.size })
    val gesture = remember { GestureState() }
    var tint by remember { mutableStateOf(CrimsonAccent) }
    val appear = remember { Animatable(0.92f) }

    LaunchedEffect(Unit) { appear.animateTo(1f, tween(durationMillis = 280)) }
    LaunchedEffect(pagerState.currentPage) {
        gesture.scale = 1f
        gesture.offset = Offset.Zero
        gesture.dragY = 0f
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(tint = tint)

        HorizontalPager(
            state = pagerState,
            userScrollEnabled = gesture.scale <= 1.01f,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val shrink = appear.value * (1f - (gesture.dragY / 2000f).coerceIn(0f, 0.2f))
                    translationY = gesture.dragY
                    scaleX = shrink
                    scaleY = shrink
                }
        ) { page ->
            ZoomablePage(
                storage = storage,
                item = items[page],
                isCurrent = page == pagerState.currentPage,
                gesture = gesture,
                onTint = { tint = it },
                onRelease = {
                    if (gesture.scale <= 1.01f && gesture.dragY > 240f) onClose()
                    gesture.dragY = 0f
                }
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassPill("${pagerState.currentPage + 1}/${items.size}")
            items.getOrNull(pagerState.currentPage)?.let { current ->
                GlassPill("Chỉnh sửa") { onEdit(current) }
            }
            GlassPill("Đóng", onClose)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ZoomablePage(
    storage: VaultStorage,
    item: VaultItem,
    isCurrent: Boolean,
    gesture: GestureState,
    onTint: (Color) -> Unit,
    onRelease: () -> Unit
) {
    val context = LocalContext.current
    var bytes by remember(item.uri) { mutableStateOf<ByteArray?>(null) }

    LaunchedEffect(item.uri) {
        bytes = withContext(Dispatchers.IO) { runCatching { storage.read(item.uri) }.getOrNull() }
    }

    LaunchedEffect(isCurrent, bytes) {
        val data = bytes
        if (isCurrent && data != null) {
            onTint(withContext(Dispatchers.Default) { dominantColor(data) })
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(isCurrent) {
                if (!isCurrent) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var event: PointerEvent
                    do {
                        event = awaitPointerEvent()
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        if (event.changes.size > 1 || gesture.scale > 1.01f) {
                            val newScale = (gesture.scale * zoomChange).coerceIn(1f, 5f)
                            gesture.offset = if (newScale > 1.01f) gesture.offset + panChange else Offset.Zero
                            gesture.scale = newScale
                            event.changes.forEach { it.consume() }
                        } else {
                            gesture.dragY = max(0f, gesture.dragY + panChange.y)
                            if (abs(panChange.y) > abs(panChange.x)) event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    onRelease()
                }
            },
        contentAlignment = Alignment.Center
    ) {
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
                        if (isCurrent) {
                            scaleX = gesture.scale
                            scaleY = gesture.scale
                            translationX = gesture.offset.x
                            translationY = gesture.offset.y
                        }
                    }
            )
        }
    }
}

@Composable
private fun GlassPill(label: String, onClick: (() -> Unit)? = null) {
    Box(
        modifier = Modifier
            .glassPanel(RoundedCornerShape(50))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, color = Color.White)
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
