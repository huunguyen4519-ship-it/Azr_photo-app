package com.azr.photo.smart

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import java.io.IOException
import kotlin.math.max

data class ImageAnalysis(val labels: String, val ocrText: String, val phash: Long)

/**
 * Phân tích một ảnh đã giải mã trong RAM. Mọi bước đều chạy offline trên máy.
 * Ảnh được thu nhỏ về tối đa 1024px trước khi đưa vào model để tiết kiệm bộ nhớ.
 */
class ImageAnalyzer {

    private val labeler = ImageLabeling.getClient(
        ImageLabelerOptions.Builder().setConfidenceThreshold(0.6f).build()
    )
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun analyze(bytes: ByteArray): ImageAnalysis {
        val bitmap = decodeSampled(bytes, MAX_SIDE)
        try {
            val input = InputImage.fromBitmap(bitmap, 0)
            val labels = labeler.process(input).await().joinToString(" ") { it.text.lowercase() }
            val text = recognizer.process(input).await().text.lowercase()
            val hash = PerceptualHash.compute(bitmap)
            return ImageAnalysis(labels = labels, ocrText = text, phash = hash)
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeSampled(bytes: ByteArray, maxSide: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: throw IOException("Không giải mã được ảnh")
    }

    private companion object {
        const val MAX_SIDE = 1024
    }
}
