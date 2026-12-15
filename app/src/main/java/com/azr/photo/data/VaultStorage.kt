package com.azr.photo.data

import android.content.Context
import android.content.Intent
import android.net.Uri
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
