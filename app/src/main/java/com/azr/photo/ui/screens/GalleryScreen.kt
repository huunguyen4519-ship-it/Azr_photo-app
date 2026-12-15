package com.azr.photo.ui.screens

import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.azr.photo.image.VaultImage
import com.azr.photo.image.VaultImageLoader
import com.azr.photo.data.Partition
import com.azr.photo.data.VaultItem
import com.azr.photo.data.VaultStorage
import com.azr.photo.smart.SmartIndex
import com.azr.photo.ui.glass.AmbientBackground
import com.azr.photo.ui.glass.glassPanel
import com.azr.photo.ui.glass.solidGlass
import com.azr.photo.ui.theme.CrimsonAccent
import com.azr.photo.ui.theme.CrimsonLight
import com.azr.photo.ui.theme.GraphiteBase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class PendingAction { EXPORT, DELETE }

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
    val smart = remember { SmartIndex(context) }

    var items by remember { mutableStateOf<List<VaultItem>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    var editing by remember { mutableStateOf<VaultItem?>(null) }
    var selection by remember { mutableStateOf(setOf<String>()) }
    var pendingAction by remember { mutableStateOf<PendingAction?>(null) }
    var chromeVisible by remember { mutableStateOf(true) }
    var deleteOriginals by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var matchUris by remember { mutableStateOf<Set<String>?>(null) }
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var duplicates by remember { mutableStateOf<List<List<String>>?>(null) }

    LaunchedEffect(partition, reload) {
        items = withContext(Dispatchers.IO) { storage.list(partition) }
        smart.indexPending(storage, partition, items) { done, total -> progress = done to total }
        progress = null
        matchUris = if (query.isBlank()) null else smart.search(partition, query)
    }

    LaunchedEffect(query) {
        matchUris = if (query.isBlank()) null else smart.search(partition, query)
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

    val shown = matchUris?.let { set -> items.filter { it.uri.toString() in set } } ?: items
    val selecting = selection.isNotEmpty()

    // Cuộn lên (ngón tay vuốt lên) thì ẩn thanh trên, cuộn xuống thì hiện lại.
    val scrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -4f) chromeVisible = false
                else if (available.y > 4f) chromeVisible = true
                return Offset.Zero
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().nestedScroll(scrollConnection)) {
        AmbientBackground(tint = CrimsonAccent)

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            // Thanh trên nằm trong bố cục, không đè lên lưới. Có nền tối mờ dần để chữ luôn rõ.
            AnimatedVisibility(
                visible = chromeVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(GraphiteBase, GraphiteBase.copy(alpha = 0.6f))))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("azr photo", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassChip("Cài đặt", onSettings)
                            GlassChip("Khóa", onLock)
                        }
                    }

                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Tìm trong ảnh", color = Color(0xFF9A9AA8)) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = CrimsonLight,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .solidGlass(RoundedCornerShape(20.dp))
                            .height(56.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.glassPanel(RoundedCornerShape(50)).padding(start = 14.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Xóa ảnh gốc sau khi nhập", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = deleteOriginals,
                                onCheckedChange = { deleteOriginals = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = CrimsonLight,
                                    uncheckedThumbColor = Color(0xFFB8B8C4),
                                    uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
                                ),
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                        GlassChip("Tìm ảnh trùng") {
                            scope.launch {
                                duplicates = withContext(Dispatchers.IO) { smart.duplicateGroups(partition) }
                            }
                        }
                    }

                    progress?.let { (done, total) ->
                        Text(
                            "Đang phân tích ảnh $done/$total",
                            color = Color(0xFFB8B8C4),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (shown.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            if (items.isEmpty()) "Kho đang trống.\nBấm \"Thêm ảnh\" bên dưới để bắt đầu."
                            else "Không có ảnh nào khớp với từ khóa.",
                            color = Color(0xFFB8B8C4),
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(110.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 120.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(shown, key = { it.uri.toString() }) { item ->
                            val key = item.uri.toString()
                            Thumb(
                                item = item,
                                selected = key in selection,
                                onClick = {
                                    if (selecting) {
                                        selection = if (key in selection) selection - key else selection + key
                                    } else {
                                        viewerIndex = shown.indexOf(item)
                                    }
                                },
                                onLongClick = { selection = selection + key }
                            )
                        }
                    }
                }

                // Mờ dần ở đáy để nút bên dưới không đè chữ trên ảnh.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, GraphiteBase)))
                )

                if (selecting) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp)
                            .solidGlass(RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "${selection.size} đã chọn",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(start = 6.dp, end = 4.dp)
                        )
                        GlassChip("Giải mã") { pendingAction = PendingAction.EXPORT }
                        GlassChip("Xóa") { pendingAction = PendingAction.DELETE }
                        GlassChip("Hủy") { selection = emptySet() }
                    }
                } else {
                    AnimatedVisibility(
                        visible = chromeVisible,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Box(
                            modifier = Modifier
                                .solidGlass(RoundedCornerShape(50))
                                .clickable(enabled = !busy) {
                                    pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                                .padding(horizontal = 28.dp, vertical = 14.dp)
                        ) {
                            Text(
                                if (busy) "Đang mã hóa..." else "+  Thêm ảnh",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }

        viewerIndex?.let { index ->
            ViewerScreen(
                storage = storage,
                items = shown,
                startIndex = index,
                onClose = { viewerIndex = null },
                onEdit = { item ->
                    viewerIndex = null
                    editing = item
                }
            )
        }

        editing?.let { item ->
            EditorScreen(
                storage = storage,
                partition = partition,
                item = item,
                onClose = { editing = null },
                onSaved = { old ->
                    editing = null
                    scope.launch {
                        smart.forget(old.uri.toString())
                        reload++
                    }
                }
            )
        }

        pendingAction?.let { action ->
            val count = selection.size
            Dialog(onDismissRequest = { pendingAction = null }) {
                Column(
                    modifier = Modifier.solidGlass(RoundedCornerShape(28.dp)).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        if (action == PendingAction.EXPORT) "Giải mã $count ảnh ra thư viện?"
                        else "Xóa $count ảnh khỏi kho?",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        if (action == PendingAction.EXPORT)
                            "Ảnh sẽ được lưu vào Pictures/azr photo và bị xóa khỏi kho mã hóa. Sau khi giải mã, ảnh không còn được bảo vệ."
                        else "Ảnh sẽ bị xóa khỏi kho. Thao tác này không hoàn tác được.",
                        color = Color(0xFFB8B8C4),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { pendingAction = null }) {
                            Text("Hủy", color = Color(0xFFB8B8C4))
                        }
                        TextButton(onClick = {
                            val targets = shown.filter { it.uri.toString() in selection }
                            pendingAction = null
                            selection = emptySet()
                            scope.launch {
                                busy = true
                                withContext(Dispatchers.IO) {
                                    targets.forEach { item ->
                                        runCatching {
                                            if (action == PendingAction.EXPORT) storage.exportToGallery(item)
                                            storage.delete(item.uri)
                                            smart.forget(item.uri.toString())
                                        }
                                    }
                                }
                                busy = false
                                reload++
                            }
                        }) {
                            Text(
                                if (action == PendingAction.EXPORT) "Giải mã" else "Xóa",
                                color = CrimsonLight
                            )
                        }
                    }
                }
            }
        }

        duplicates?.let { groups ->
            val extras = groups.flatMap { it.drop(1) }
            Dialog(onDismissRequest = { duplicates = null }) {
                Column(
                    modifier = Modifier.solidGlass(RoundedCornerShape(28.dp)).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        if (groups.isEmpty()) "Không có ảnh trùng"
                        else "Có ${groups.size} nhóm ảnh trùng, ${extras.size} ảnh thừa",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { duplicates = null }) {
                            Text("Đóng", color = Color(0xFFB8B8C4))
                        }
                        if (extras.isNotEmpty()) {
                            TextButton(onClick = {
                                duplicates = null
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        extras.forEach { uri ->
                                            storage.delete(Uri.parse(uri))
                                            smart.forget(uri)
                                        }
                                    }
                                    reload++
                                }
                            }) {
                                Text("Xóa ảnh thừa", color = CrimsonLight)
                            }
                        }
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
        Text(label, color = Color.White, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Ô ảnh thu nhỏ. Ảnh được Coil tải qua VaultImageLoader: giải mã, decode ở 256px và cache trong bộ nhớ.
 * Nhấn giữ để chọn; khi đang chọn thì nhấn để chọn thêm. Không dùng blur trong ô để cuộn mượt.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Thumb(
    item: VaultItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1A1A22))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(VaultImage(item.uri))
                .memoryCacheKey(item.uri.toString())
                .size(256)
                .crossfade(true)
                .build(),
            imageLoader = VaultImageLoader.get(context),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(2.dp, CrimsonLight, RoundedCornerShape(16.dp))
                    .background(CrimsonAccent.copy(alpha = 0.3f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(CrimsonLight),
                contentAlignment = Alignment.Center
            ) {
                Text("✓", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
