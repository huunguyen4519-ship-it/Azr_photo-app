package com.azr.photo.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.azr.photo.security.CryptoManager
import java.io.IOException
import java.util.UUID

/** Hai kho con nằm trong thư mục người dùng chọn. Tên trung tính để không lộ mục đích. */
enum class Partition(val folderName: String) {
    REAL("main_store"),
    DECOY("secondary_store")
}

data class VaultItem(val uri: Uri, val name: String, val modified: Long)

/**
 * Lưu ảnh đã mã hóa vào thư mục riêng do người dùng chọn qua Storage Access Framework.
 * Mỗi ảnh là một tệp ngẫu nhiên, nội dung là blob AES-GCM, nên tên và nội dung đều không đọc được.
 */
class VaultStorage(private val context: Context) {

    private val prefs = context.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)
    private val resolver get() = context.contentResolver

    fun isFolderReady(): Boolean {
        val uri = folderUri() ?: return false
        val granted = resolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission && it.isWritePermission
        }
        return granted && DocumentFile.fromTreeUri(context, uri)?.canWrite() == true
    }

    fun saveFolder(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        resolver.takePersistableUriPermission(treeUri, flags)
        prefs.edit().putString(KEY_FOLDER, treeUri.toString()).apply()
        Partition.values().forEach { partitionDir(it) }
    }

    fun list(partition: Partition): List<VaultItem> {
        val dir = partitionDir(partition) ?: return emptyList()
        return dir.listFiles()
            .filter { it.isFile }
            .map { VaultItem(it.uri, it.name.orEmpty(), it.lastModified()) }
            .sortedByDescending { it.modified }
    }

    fun add(partition: Partition, plain: ByteArray): VaultItem {
        val dir = partitionDir(partition) ?: throw IOException("Chưa chọn thư mục lưu ảnh")
        val file = dir.createFile("application/octet-stream", UUID.randomUUID().toString())
            ?: throw IOException("Không tạo được tệp trong thư mục")
        val blob = CryptoManager.encrypt(plain)
        val stream = resolver.openOutputStream(file.uri, "wt")
            ?: throw IOException("Không ghi được tệp")
        stream.use { it.write(blob) }
        return VaultItem(file.uri, file.name.orEmpty(), file.lastModified())
    }

    /** Trả về ảnh đã giải mã trong RAM. Không ghi bản rõ ra đĩa. */
    fun read(uri: Uri): ByteArray {
        val blob = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("Không đọc được tệp")
        return CryptoManager.decrypt(blob)
    }

    fun delete(uri: Uri): Boolean =
        DocumentFile.fromSingleUri(context, uri)?.delete() ?: false

    /**
     * Giải mã một ảnh và lưu ra thư viện chung (Pictures/azr photo).
     * Sau bước này ảnh không còn được mã hóa, nên người gọi phải tự xóa bản trong kho nếu muốn.
     */
    fun exportToGallery(item: VaultItem) {
        val bytes = read(item.uri)
        val mime = detectMime(bytes)
        val extension = when (mime) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "azr_${System.currentTimeMillis()}.$extension")
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/azr photo")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val target = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Không tạo được ảnh trong thư viện")
        resolver.openOutputStream(target)?.use { it.write(bytes) }
            ?: throw IOException("Không ghi được ảnh ra thư viện")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(target, done, null, null)
        }
    }

    private fun detectMime(b: ByteArray): String = when {
        b.size > 3 && b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte() -> "image/jpeg"
        b.size > 4 && b[0] == 0x89.toByte() && b[1] == 0x50.toByte() -> "image/png"
        b.size > 12 && String(b, 0, 4) == "RIFF" && String(b, 8, 4) == "WEBP" -> "image/webp"
        else -> "image/jpeg"
    }

    private fun folderUri(): Uri? = prefs.getString(KEY_FOLDER, null)?.let(Uri::parse)

    private fun partitionDir(partition: Partition): DocumentFile? {
        val root = folderUri()?.let { DocumentFile.fromTreeUri(context, it) } ?: return null
        return root.findFile(partition.folderName)?.takeIf { it.isDirectory }
            ?: root.createDirectory(partition.folderName)
    }

    private companion object {
        const val KEY_FOLDER = "vault_folder_uri"
    }
}
