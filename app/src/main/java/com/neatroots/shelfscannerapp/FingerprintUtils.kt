package com.neatroots.shelfscannerapp

import android.graphics.Rect
import androidx.camera.core.ImageProxy
import kotlin.math.max
import kotlin.math.min

object FingerprintUtils {
    
    fun dHash64(imageProxy: ImageProxy, bbox: Rect): ULong {
        val rotation = ((imageProxy.imageInfo.rotationDegrees % 360) + 360) % 360

        val rawW = imageProxy.width
        val rawH = imageProxy.height

        val uprightW = if (rotation == 90 || rotation == 270) rawH else rawW
        val uprightH = if (rotation == 90 || rotation == 270) rawW else rawH

        val left = bbox.left.coerceIn(0, uprightW - 1)
        val top = bbox.top.coerceIn(0, uprightH - 1)
        val right = bbox.right.coerceIn(left + 1, uprightW)
        val bottom = bbox.bottom.coerceIn(top + 1, uprightH)

        val w = max(1, right - left)
        val h = max(1, bottom - top)

        // dHash uses a 9x8 sample grid, compared horizontally => 8*8 = 64 bits
        val cols = 9
        val rows = 8

        val planeY = imageProxy.planes[0]
        val buf = planeY.buffer
        val rowStride = planeY.rowStride

        fun yAtRaw(x: Int, y: Int): Int {
            val cx = x.coerceIn(0, rawW - 1)
            val cy = y.coerceIn(0, rawH - 1)
            val idx = cy * rowStride + cx
            return buf.get(idx).toInt() and 0xFF
        }

        fun yAtUpright(x: Int, y: Int): Int {
            return when (rotation) {
                0 -> yAtRaw(x, y)
                90 -> {
                    // uprightW = rawH, uprightH = rawW
                    val rawX = y
                    val rawY = rawH - 1 - x
                    yAtRaw(rawX, rawY)
                }
                180 -> {
                    val rawX = rawW - 1 - x
                    val rawY = rawH - 1 - y
                    yAtRaw(rawX, rawY)
                }
                270 -> {
                    val rawX = rawW - 1 - y
                    val rawY = x
                    yAtRaw(rawX, rawY)
                }
                else -> yAtRaw(x, y)
            }
        }

        // sample intensities
        val samples = Array(rows) { IntArray(cols) }
        for (r in 0 until rows) {
            val fy = (r + 0.5f) / rows
            val uy = min(uprightH - 1, top + (fy * h).toInt())
            for (c in 0 until cols) {
                val fx = (c + 0.5f) / cols
                val ux = min(uprightW - 1, left + (fx * w).toInt())
                samples[r][c] = yAtUpright(ux, uy)
            }
        }

        var hash = 0UL
        var bit = 0
        for (r in 0 until rows) {
            for (c in 0 until cols - 1) {
                val a = samples[r][c]
                val b = samples[r][c + 1]
                if (a > b) {
                    hash = hash or (1UL shl bit)
                }
                bit++
            }
        }
        return hash
    }

    fun hammingDistance(a: ULong, b: ULong): Int {
        return (a xor b).countOneBits()
    }
}

