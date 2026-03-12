package com.neatroots.shelfscannerapp

import android.graphics.Bitmap
import android.graphics.ImageFormat
import androidx.annotation.WorkerThread
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream
import android.graphics.Rect as GRect
import android.graphics.YuvImage

/**
 * YUV_420_888 -> bitmap converter using a safe (non-RenderScript) path.
 *
 * This converts to NV21, then uses [YuvImage] to JPEG and decodes to a Bitmap.
 * Trade-off: slower than GPU/RenderScript, but compatible with modern SDK/AGP.
 */
class YuvToRgbConverter {
    private var nv21Buffer: ByteArray? = null
    private val jpegOut = ByteArrayOutputStream(1024 * 1024)

    @WorkerThread
    fun toBitmap(imageProxy: ImageProxy): Bitmap? {
        val image = imageProxy.image ?: return null
        require(image.format == ImageFormat.YUV_420_888) { "Invalid image format: ${image.format}" }

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val ySize = yPlane.buffer.remaining()
        val uSize = uPlane.buffer.remaining()
        val vSize = vPlane.buffer.remaining()

        val nv21 = nv21Buffer?.takeIf { it.size == ySize + uSize + vSize }
            ?: ByteArray(ySize + uSize + vSize).also { nv21Buffer = it }

        yPlane.buffer.get(nv21, 0, ySize)
        vPlane.buffer.get(nv21, ySize, vSize)
        uPlane.buffer.get(nv21, ySize + vSize, uSize)

        val yuvImage = YuvImage(
            nv21,
            ImageFormat.NV21,
            imageProxy.width,
            imageProxy.height,
            null
        )

        jpegOut.reset()
        val ok = yuvImage.compressToJpeg(GRect(0, 0, imageProxy.width, imageProxy.height), 75, jpegOut)
        if (!ok) return null

        val jpeg = jpegOut.toByteArray()
        // Avoid inBitmap reuse here: the analyzer may recycle the returned bitmap, which can
        // make subsequent decodes crash if we attempt to reuse a recycled bitmap.
        return android.graphics.BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
    }
}

