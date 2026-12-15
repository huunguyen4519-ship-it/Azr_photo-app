package com.azr.photo.smart

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert

/**
 * Chỉ mục tìm kiếm: nhãn ảnh, chữ đọc được và mã băm pHash.
 * Nằm trong bộ nhớ riêng của app (không sao lưu, allowBackup = false). Không chứa bản rõ của ảnh.
 */
@Entity(tableName = "image_index")
data class ImageIndexEntry(
    @PrimaryKey val uri: String,
    val partition: String,
    val labels: String,
    val ocrText: String,
    val phash: Long
)

@Dao
interface ImageIndexDao {

    @Upsert
    suspend fun upsert(entry: ImageIndexEntry)

    @Query("SELECT uri FROM image_index WHERE partition = :partition")
    suspend fun indexedUris(partition: String): List<String>

    @Query("SELECT * FROM image_index WHERE partition = :partition")
    suspend fun all(partition: String): List<ImageIndexEntry>

    @Query(
        "SELECT uri FROM image_index WHERE partition = :partition " +
            "AND (labels LIKE '%' || :query || '%' OR ocrText LIKE '%' || :query || '%')"
    )
    suspend fun search(partition: String, query: String): List<String>

    @Query("DELETE FROM image_index WHERE uri = :uri")
    suspend fun delete(uri: String)
}

@Database(entities = [ImageIndexEntry::class], version = 1, exportSchema = false)
abstract class SmartIndexDatabase : RoomDatabase() {

    abstract fun dao(): ImageIndexDao

    companion object {
        @Volatile
        private var instance: SmartIndexDatabase? = null

        fun get(context: Context): SmartIndexDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SmartIndexDatabase::class.java,
                    "smart_index.db"
                ).build().also { instance = it }
            }
    }
}
