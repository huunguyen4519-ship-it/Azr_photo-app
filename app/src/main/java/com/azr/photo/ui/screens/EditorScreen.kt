package com.azr.photo.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.azr.photo.data.Partition
import com.azr.photo.data.VaultItem
import com.azr.photo.data.VaultStorage
import com.azr.photo.edit.CropRatio
import com.azr.photo.edit.EditState
import com.azr.photo.edit.ImageEditor
import com.azr.photo.ui.glass.AmbientBackground
import com.azr.photo.ui.glass.glassPanel
import com.azr.photo.ui.theme.CrimsonAccent
import com.azr.photo.ui.theme.CrimsonLight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Bộ chỉnh sửa: xoay, lật, cắt, sáng, tương phản, bão hòa, đen trắng.
 * Xem trước trên bản thu nhỏ; khi lưu, ảnh được xử lý ở độ phân giải gốc rồi mã hóa lại.
 * Ảnh mới thay thế ảnh cũ trong kho.
 */
@Composable
fun EditorScreen(
    storage: VaultStorage,
    partition: Partition,
    item: VaultItem,
    onClose: () -> Unit,
    onSaved: (VaultItem) -> Unit
) {
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf<ByteArray?>(null) }
    var smallSource by remember { mutableStateOf<Bitmap?>(null) }
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    var state by remember { mutableStateOf(EditState()) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(item.uri) {
        val bytes = withContext(Dispatchers.IO) { runCatching { storage.read(item.uri) }.getOrNull() }
        if (bytes != null) {
            source = bytes
            smallSource = withContext(Dispatchers.Default) { ImageEditor.decode(bytes, 1024) }
        }
    }

    LaunchedEffect(smallSource, state) {
        val small = smallSource ?: return@LaunchedEffect
        preview = withContext(Dispatchers.Default) { ImageEditor.render(small, state).asImageBitmap() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(tint = CrimsonAccent)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Chỉnh sửa", style = MaterialTheme.typography.titleLarge, color = Color.White)

            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                preview?.let {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassPanel(RoundedCornerShape(28.dp))
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Xoay") { state = state.copy(rotation = (state.rotation + 90) % 360) }
                    Chip("Lật ngang") { state = state.copy(flipH = !state.flipH) }
                    Chip("Lật dọc") { state = state.copy(flipV = !state.flipV) }
                    Chip(if (state.grayscale) "Màu" else "Đen trắng") {
                        state = state.copy(grayscale = !state.grayscale)
                    }
                }

                Text("Độ sáng", color = Color.White)
                Slider(
                    value = state.brightness,
                    onValueChange = { state = state.copy(brightness = it) },
                    valueRange = -1f..1f
                )
                Text("Tương phản", color = Color.White)
                Slider(
                    value = state.contrast,
                    onValueChange = { state = state.copy(contrast = it) },
                    valueRange = 0f..2f
                )
                Text("Bão hòa màu", color = Color.White)
                Slider(
                    value = state.saturation,
                    onValueChange = { state = state.copy(saturation = it) },
                    valueRange = 0f..2f
                )

                Text("Tỷ lệ cắt", color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CropRatio.values().forEach { ratio ->
                        Chip(
                            label = ratio.label,
                            highlighted = state.crop == ratio
                        ) { state = state.copy(crop = ratio) }
                    }
                }

                if (failed) Text("Không lưu được ảnh, thử lại", color = CrimsonLight)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Hủy", onClick = onClose)
                    Spacer(Modifier.height(0.dp))
                    Chip(if (saving) "Đang lưu..." else "Lưu") {
                        if (!saving) {
                            scope.launch {
                                saving = true
                                failed = false
                                val ok = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val src = source ?: throw IllegalStateException("Chưa tải xong ảnh")
                                        val encoded = withContext(Dispatchers.Default) {
                                            ImageEditor.encodeJpeg(
                                                ImageEditor.render(ImageEditor.decode(src, 4096), state)
                                            )
                                        }
                                        storage.add(partition, encoded)
                                        storage.delete(item.uri)
                                    }.isSuccess
                                }
                                saving = false
                                if (ok) onSaved(item) else failed = true
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Chip(label: String, highlighted: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .glassPanel(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, color = if (highlighted) CrimsonLight else Color.White)
    }
}
