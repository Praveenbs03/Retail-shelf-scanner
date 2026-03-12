package com.neatroots.shelfscannerapp

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.compose.ui.geometry.Rect as ComposeRect
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max

/**
 * Higher-accuracy analyzer for small objects:
 * - Converts the frame to an upright bitmap
 * - Runs ML Kit object detection on a 2x2 tile grid
 * - Offsets/merges detections into the full upright coordinate space
 * - Maps boxes onto the PreviewView via OutputTransform
 *
 * Trade-off: more CPU and lower FPS than single-pass streaming.
 */
class MlKitTiledObjectAnalyzer(
    private val onDetections: (FrameDetections) -> Unit,
    private val tileRows: Int = 2,
    private val tileCols: Int = 2,
    private val taskTimeoutMs: Long = 250,
    private val minAnalyzeIntervalMs: Long = 180, // ~5-6 FPS; prevents overload/OOM on devices
) : ImageAnalysis.Analyzer {

    private val isProcessing = AtomicBoolean(false)
    private val lastAnalyzedAtMs = AtomicLong(0)

    private val detector = ObjectDetection.getClient(
        ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
    )

    private val converter = YuvToRgbConverter()

    override fun analyze(imageProxy: ImageProxy) {
        val now = android.os.SystemClock.elapsedRealtime()
        val last = lastAnalyzedAtMs.get()
        if (now - last < minAnalyzeIntervalMs) {
            imageProxy.close()
            return
        }

        if (!isProcessing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }
        lastAnalyzedAtMs.set(now)

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            isProcessing.set(false)
            imageProxy.close()
            return
        }

        try {
            // Convert to bitmap (raw orientation), then rotate to upright.
            val rawBitmap = converter.toBitmap(imageProxy) ?: run {
                isProcessing.set(false)
                imageProxy.close()
                return
            }
            var uprightBitmap: Bitmap? = null
            try {
                uprightBitmap = BitmapUtils.rotate(rawBitmap, imageProxy.imageInfo.rotationDegrees)

                val up = uprightBitmap
                val uprightW = up.width
                val uprightH = up.height

                val tiles = computeTiles(uprightW, uprightH, tileRows, tileCols)
                val detections = ArrayList<MappedDetection>()

                for (tile in tiles) {
                    val tileBmp = Bitmap.createBitmap(
                        up,
                        tile.left,
                        tile.top,
                        tile.width().coerceAtLeast(1),
                        tile.height().coerceAtLeast(1)
                    )

                    try {
                        val input = InputImage.fromBitmap(tileBmp, 0)
                        val objects: List<DetectedObject> = try {
                            Tasks.await(detector.process(input), taskTimeoutMs, TimeUnit.MILLISECONDS)
                        } catch (_: Throwable) {
                            emptyList()
                        }

                        for (obj in objects) {
                            val bb = obj.boundingBox
                            if (bb.width() <= 0 || bb.height() <= 0) continue

                            // Offset from tile-local coords to upright-full coords.
                            val fullBb = Rect(
                                bb.left + tile.left,
                                bb.top + tile.top,
                                bb.right + tile.left,
                                bb.bottom + tile.top
                            )
                            val leftN = (fullBb.left.toFloat() / uprightW.toFloat()).coerceIn(0f, 1f)
                            val topN = (fullBb.top.toFloat() / uprightH.toFloat()).coerceIn(0f, 1f)
                            val rightN = (fullBb.right.toFloat() / uprightW.toFloat()).coerceIn(0f, 1f)
                            val bottomN = (fullBb.bottom.toFloat() / uprightH.toFloat()).coerceIn(0f, 1f)
                            val rect = ComposeRect(leftN, topN, rightN, bottomN)
                            val label = obj.labels.firstOrNull()?.text

                            // Fingerprint uses ImageProxy + upright bbox coords, so it stays stable across frames.
                            val fp = FingerprintUtils.dHash64(imageProxy, fullBb)

                            detections += MappedDetection(
                                rect = rect,
                                label = label,
                                trackingId = obj.trackingId, // often null in SINGLE_IMAGE_MODE; fingerprint handles dedupe
                                fingerprint64 = fp
                            )
                        }
                    } finally {
                        tileBmp.recycle()
                    }
                }

                onDetections(FrameDetections(detections))
            } finally {
                // rawBitmap may be the same instance as uprightBitmap when rotation=0; recycle defensively
                try {
                    if (uprightBitmap != null && uprightBitmap !== rawBitmap) {
                        uprightBitmap.recycle()
                    }
                } catch (_: Throwable) {}
                try { rawBitmap.recycle() } catch (_: Throwable) {}
            }
        } catch (e: Throwable) {
            android.util.Log.w("ShelfScanner", "Frame analysis failed (tiled)", e)
        } finally {
            isProcessing.set(false)
            imageProxy.close()
        }
    }

    private fun computeTiles(w: Int, h: Int, rows: Int, cols: Int): List<Rect> {
        val r = max(1, rows)
        val c = max(1, cols)
        val tileW = w / c
        val tileH = h / r
        val out = ArrayList<Rect>(r * c)
        for (ry in 0 until r) {
            for (cx in 0 until c) {
                val left = cx * tileW
                val top = ry * tileH
                val right = if (cx == c - 1) w else (left + tileW)
                val bottom = if (ry == r - 1) h else (top + tileH)
                out += Rect(left, top, right, bottom)
            }
        }
        return out
    }
}

