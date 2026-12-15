package com.azr.photo.smart

import android.graphics.Bitmap
import kotlin.math.PI
import kotlin.math.cos

/**
 * pHash 64-bit: thu ảnh về 32x32 thang xám, DCT, lấy 8x8 hệ số tần số thấp,
 * so với trung vị để tạo bit. Hai ảnh gần giống nhau có khoảng cách Hamming nhỏ.
 */
object PerceptualHash {

    private const val SIZE = 32
    private const val LOW = 8

    fun compute(source: Bitmap): Long {
        val small = Bitmap.createScaledBitmap(source, SIZE, SIZE, true)
        val gray = Array(SIZE) { DoubleArray(SIZE) }
        for (y in 0 until SIZE) {
            for (x in 0 until SIZE) {
                val p = small.getPixel(x, y)
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                gray[y][x] = 0.299 * r + 0.587 * g + 0.114 * b
            }
        }
        if (small !== source) small.recycle()

        val coeffs = DoubleArray(LOW * LOW)
        for (v in 0 until LOW) {
            for (u in 0 until LOW) {
                var sum = 0.0
                for (y in 0 until SIZE) {
                    val cy = cos((2 * y + 1) * v * PI / (2 * SIZE))
                    for (x in 0 until SIZE) {
                        sum += gray[y][x] * cos((2 * x + 1) * u * PI / (2 * SIZE)) * cy
                    }
                }
                coeffs[v * LOW + u] = sum
            }
        }

        // Trung vị lấy từ các hệ số ngoài DC (phần tử đầu tiên).
        val median = coeffs.drop(1).sorted()[(LOW * LOW - 1) / 2]
        var hash = 0L
        coeffs.forEachIndexed { index, value ->
            if (value > median) hash = hash or (1L shl index)
        }
        return hash
    }

    fun distance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)
}
