package com.azr.photo.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import com.azr.photo.ui.glass.solidGlass
import com.azr.photo.ui.theme.CrimsonAccent
import com.azr.photo.ui.theme.CrimsonLight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Bộ chỉnh sửa. Ảnh xem trước chiếm phần lớn màn hình, bảng điều khiển nằm phía dưới và không cuộn.
 * Khi lưu, ảnh được xử lý ở độ phân giải gốc rồi mã hóa lại và thay thế ảnh cũ trong kho.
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
        } else {
            failed = true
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Chỉnh sửa", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(
                    if (failed) "Không tải được ảnh" else "Xem trước",
                    color = if (failed) CrimsonLight else Color(0xFFB8B8C4)
                )
            }

            // Ảnh xem trước: chiếm toàn bộ phần còn lại của màn hình.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .glassPanel(RoundedCornerShape(24.dp))
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                preview?.let {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Bảng điều khiển: không cuộn, các hàng nút cuộn ngang khi thiếu chỗ.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .solidGlass(RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ChipRow {
                    Chip("Xoay 90°") { state = state.copy(rotation = (state.rotation + 90) % 360) }
                    Chip("Lật ngang") { state = state.copy(flipH = !state.flipH) }
                    Chip("Lật dọc") { state = state.copy(flipV = !state.flipV) }
                    Chip(if (state.grayscale) "Có màu" else "Đen trắng", highlighted = state.grayscale) {
                        state = state.copy(grayscale = !state.grayscale)
                    }
                }

                SliderRow(
                    label = "Độ sáng",
                    value = state.brightness,
                    range = -1f..1f,
                    display = { "${(it * 100).toInt()}" }
                ) { state = state.copy(brightness = it) }
                SliderRow(
                    label = "Tương phản",
                    value = state.contrast,
                    range = 0f..2f,
                    display = { "${(it * 100).toInt()}%" }
                ) { state = state.copy(contrast = it) }
                SliderRow(
                    label = "Bão hòa",
                    value = state.saturation,
                    range = 0f..2f,
                    display = { "${(it * 100).toInt()}%" }
                ) { state = state.copy(saturation = it) }

                ChipRow {
                    CropRatio.values().forEach { ratio ->
                        Chip(ratio.label, highlighted = state.crop == ratio) {
                            state = state.copy(crop = ratio)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Chip("Hủy", onClick = onClose)
                    Box(modifier = Modifier.padding(start = 8.dp)) {
                        Chip(if (saving) "Đang lưu..." else "Lưu", highlighted = true) {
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
                if (failed && !saving) {
                    Text("Không lưu được ảnh, thử lại.", color = CrimsonLight)
                }
            }
        }
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: (Float) -> String,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, style = MaterialTheme.typography.bodyMedium)
            Text(display(value), color = Color(0xFFB8B8C4), style = MaterialTheme.typography.bodySmall)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = CrimsonLight,
                activeTrackColor = CrimsonLight,
                inactiveTrackColor = Color.White.copy(alpha = 0.15f)
            )
        )
    }
}

@Composable
private fun Chip(label: String, highlighted: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .then(
                if (highlighted) Modifier.solidGlass(RoundedCornerShape(50))
                else Modifier.glassPanel(RoundedCornerShape(50))
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, color = if (highlighted) Color.White else Color(0xFFE6E6EE))
    }
}
