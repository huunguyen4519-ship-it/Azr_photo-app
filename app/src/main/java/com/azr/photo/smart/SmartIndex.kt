package com.azr.photo.smart

import android.content.Context
import com.azr.photo.data.Partition
import com.azr.photo.data.VaultItem
import com.azr.photo.data.VaultStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lập chỉ mục và tìm kiếm cho một kho. Chỉ phân tích những ảnh chưa có trong chỉ mục.
 */
class SmartIndex(context: Context) {

    private val dao = SmartIndexDatabase.get(context).dao()
    private val analyzer = ImageAnalyzer()

    suspend fun indexPending(
        storage: VaultStorage,
        partition: Partition,
        items: List<VaultItem>,
        onProgress: (done: Int, total: Int) -> Unit
    ) {
        val done = dao.indexedUris(partition.folderName).toHashSet()
        val pending = items.filter { it.uri.toString() !in done }
        pending.forEachIndexed { index, item ->
            val bytes = withContext(Dispatchers.IO) { runCatching { storage.read(item.uri) }.getOrNull() }
            if (bytes != null) {
                val analysis = runCatching { analyzer.analyze(bytes) }.getOrNull()
                if (analysis != null) {
                    dao.upsert(
                        ImageIndexEntry(
                            uri = item.uri.toString(),
                            partition = partition.folderName,
                            labels = analysis.labels,
                            ocrText = analysis.ocrText,
                            phash = analysis.phash
                        )
                    )
                }
            }
            onProgress(index + 1, pending.size)
        }
    }

    suspend fun search(partition: Partition, query: String): Set<String> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptySet()
        return dao.search(partition.folderName, q).toSet()
    }

    /** Các nhóm ảnh gần giống nhau (khoảng cách Hamming tối đa 5). Mỗi nhóm có ít nhất 2 ảnh. */
    suspend fun duplicateGroups(partition: Partition): List<List<String>> =
        withContext(Dispatchers.Default) {
            val groups = mutableListOf<MutableList<ImageIndexEntry>>()
            dao.all(partition.folderName).forEach { entry ->
                val group = groups.firstOrNull { g ->
                    PerceptualHash.distance(g.first().phash, entry.phash) <= DUPLICATE_THRESHOLD
                }
                if (group != null) group.add(entry) else groups.add(mutableListOf(entry))
            }
            groups.filter { it.size > 1 }.map { group -> group.map { it.uri } }
        }

    suspend fun forget(uri: String) {
        dao.delete(uri)
    }

    private companion object {
        const val DUPLICATE_THRESHOLD = 5
    }
}
