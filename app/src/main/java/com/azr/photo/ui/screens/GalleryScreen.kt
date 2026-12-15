package com.azr.photo.ui.screens

import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.azr.photo.data.Partition
import com.azr.photo.data.VaultItem
import com.azr.photo.data.VaultStorage
import com.azr.photo.ui.glass.AmbientBackground
import com.azr.photo.ui.glass.glassPanel
import com.azr.photo.ui.theme.CrimsonAccent
import com.azr.photo.ui.theme.CrimsonLight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(
    storage: VaultStorage,
    partition: Partition,
    onSettings: () -> Unit,
    onLock: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<VaultItem>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var viewing by remember { mutableStateOf<VaultItem?>(null) }
    var menuFor by remember { mutableStateOf<VaultItem?>(null) }
    var deleteOriginals by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(partition, reload) {
        items = withContext(Dispatchers.IO) { storage.list(partition) }
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { }

    val pickMedia = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(50)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                busy = true
                withContext(Dispatchers.IO) {
                    uris.forEach { uri ->
                        runCatching {
                            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            if (bytes != null) storage.add(partition, bytes)
                        }
                    }
                }
                busy = false
                reload++
                if (deleteOriginals) {
                    val request = MediaStore.createDeleteRequest(context.contentResolver, uris)
                    deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(tint = CrimsonAccent)

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("azr photo", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassChip("Cài đặt", onSettings)
                    GlassChip("Khóa", onLock)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .glassPanel(RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Xóa ảnh gốc sau khi nhập", color = Color.White)
                Switch(checked = deleteOriginals, onCheckedChange = { deleteOriginals = it })
            }

            if (items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Kho đang trống. Bấm \"Thêm ảnh\" bên dưới để bắt đầu.",
                        color = Color(0xFFB8B8C4)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(110.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 8.dp, end = 8.dp, top = 8.dp, bottom = 120.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items, key = { it.uri.toString() }) { item ->
                        Thumb(
                            item = item,
                            storage = storage,
                            onClick = { viewing = item },
                            onLongClick = { menuFor = item }
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
                .glassPanel(RoundedCornerShape(50))
                .clickable(enabled = !busy) {
                    pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                .padding(horizontal = 28.dp, vertical = 14.dp)
        ) {
            Text(if (busy) "Đang mã hóa..." else "+  Thêm ảnh", color = Color.White)
        }

        viewing?.let { item ->
            ViewerScreen(storage = storage, item = item, onClose = { viewing = null })
        }

        menuFor?.let { item ->
            Dialog(onDismissRequest = { menuFor = null }) {
                Column(
                    modifier = Modifier
                        .glassPanel(RoundedCornerShape(28.dp))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Ảnh đã chọn", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    TextButton(onClick = { viewing = item; menuFor = null }) {
                        Text("Xem ảnh", color = Color.White)
                    }
                    TextButton(onClick = {
                        val target = item
                        menuFor = null
                        scope.launch {
                            withContext(Dispatchers.IO) { storage.delete(target.uri) }
                            reload++
                        }
                    }) {
                        Text("Xóa khỏi kho", color = CrimsonLight)
                    }
                    TextButton(onClick = { menuFor = null }) {
                        Text("Đóng", color = Color(0xFFB8B8C4))
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .glassPanel(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, color = Color.White)
    }
}

/**
 * Ô ảnh thu nhỏ. Bytes đã giải mã chỉ nằm trong RAM và được Coil decode ở kích thước 256px.
 * Không dùng blur trong ô để cuộn lưới luôn mượt.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Thumb(
    item: VaultItem,
    storage: VaultStorage,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    var bytes by remember(item.uri) { mutableStateOf<ByteArray?>(null) }

    LaunchedEffect(item.uri) {
        bytes = withContext(Dispatchers.IO) { runCatching { storage.read(item.uri) }.getOrNull() }
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1A1A22))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        bytes?.let { data ->
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(data)
                    .memoryCacheKey(item.uri.toString())
                    .size(256)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
