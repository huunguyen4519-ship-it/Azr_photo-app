package com.azr.photo.image

import android.content.Context
import android.net.Uri
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.memory.MemoryCache
import coil.request.Options
import com.azr.photo.security.CryptoManager
import okio.Buffer
import java.io.IOException

/** Yêu cầu tải một ảnh đã mã hóa. Coil gọi fetcher bên dưới để giải mã khi ảnh chưa có trong cache. */
data class VaultImage(val uri: Uri)

private class VaultFetcher(
    private val image: VaultImage,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val blob = options.context.contentResolver.openInputStream(image.uri)?.use { it.readBytes() }
            ?: throw IOException("Không đọc được tệp")
        val plain = CryptoManager.decrypt(blob)
        return SourceResult(
            source = ImageSource(source = Buffer().write(plain), context = options.context),
            mimeType = null,
            dataSource = DataSource.DISK
        )
    }
}

private class VaultFetcherFactory : Fetcher.Factory<VaultImage> {
    override fun create(data: VaultImage, options: Options, imageLoader: ImageLoader): Fetcher =
        VaultFetcher(data, options)
}

/**
 * Coil loader dùng chung cho toàn app. Ảnh đã giải mã và decode được giữ trong memory cache
 * (tối đa 20% RAM), nên cuộn lưới không phải giải mã lại từ đầu.
 */
object VaultImageLoader {

    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader =
        instance ?: synchronized(this) {
            instance ?: ImageLoader.Builder(context.applicationContext)
                .components { add(VaultFetcherFactory()) }
                .memoryCache {
                    MemoryCache.Builder(context.applicationContext)
                        .maxSizePercent(0.2)
                        .build()
                }
                .build()
                .also { instance = it }
        }
}
