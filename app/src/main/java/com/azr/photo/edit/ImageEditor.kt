package com.azr.photo.edit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max

enum class CropRatio(val label: String, val ratio: Float?) {
    FREE("Tự do", null),
    SQUARE("1:1", 1f),
    THREE_FOUR("4:3", 4f / 3f),
    SIXTEEN_NINE("16:9", 16f / 9f)
}

/** Trạng thái chỉnh sửa. Mọi thay đổi đều là bản ghi lại, không sửa ảnh gốc cho đến khi bấm Lưu. */
data class EditState(
    val rotation: Int = 0,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val grayscale: Boolean = false,
    val crop: CropRatio = CropRatio.FREE
)

object ImageEditor {

    fun decode(bytes: ByteArray, maxSide: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: throw IOException("Không giải mã được ảnh")
    }

    /** Áp dụng xoay, lật, cắt và chỉnh màu lên một bitmap. Hàm này không sửa bitmap đầu vào. */
    fun render(source: Bitmap, state: EditState): Bitmap {
        val matrix = Matrix().apply {
            postRotate(state.rotation.toFloat())
            postScale(if (state.flipH) -1f else 1f, if (state.flipV) -1f else 1f)
        }
        val transformed = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        val cropped = state.crop.ratio?.let { cropCenter(transformed, it) } ?: transformed

        val color = ColorMatrix()
        if (state.grayscale) color.setSaturation(0f) else color.setSaturation(state.saturation)
        val c = state.contrast
        val t = (1f - c) * 128f + state.brightness * 255f
        color.postConcat(
            ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )

        val out = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(cropped, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(color) })
        return out
    }

    fun encodeJpeg(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        return out.toByteArray()
    }

    private fun cropCenter(bitmap: Bitmap, ratio: Float): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val (cw, ch) = if (w.toFloat() / h > ratio) {
            (h * ratio).toInt() to h
        } else {
            w to (w / ratio).toInt()
        }
        return Bitmap.createBitmap(bitmap, (w - cw) / 2, (h - ch) / 2, cw, ch)
    }
}
