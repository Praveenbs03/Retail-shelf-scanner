package com.neatroots.shelfscannerapp

import android.graphics.Bitmap
import android.graphics.Matrix

object BitmapUtils {
    fun rotate(bitmap: Bitmap, rotationDegrees: Int): Bitmap {
        val rot = ((rotationDegrees % 360) + 360) % 360
        if (rot == 0) return bitmap
        val m = Matrix().apply { postRotate(rot.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
    }
}

