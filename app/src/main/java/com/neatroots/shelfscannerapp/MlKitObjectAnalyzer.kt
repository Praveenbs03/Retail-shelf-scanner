package com.neatroots.shelfscannerapp

import android.graphics.RectF
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.view.transform.CoordinateTransform
import androidx.camera.view.transform.ImageProxyTransformFactory
import androidx.camera.view.transform.OutputTransform
import androidx.compose.ui.geometry.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import java.util.concurrent.atomic.AtomicBoolean

class MlKitObjectAnalyzer(
    private val outputTransformProvider: () -> OutputTransform?,
    private val onDetections: (FrameDetections) -> Unit,
) : ImageAnalysis.Analyzer {

    private val isProcessing = AtomicBoolean(false)

    private val detector = ObjectDetection.getClient(
        ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
    )

    override fun analyze(imageProxy: ImageProxy) {
        if (!isProcessing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            isProcessing.set(false)
            imageProxy.close()
            return
        }

        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

        detector.process(inputImage)
            .addOnSuccessListener { objects ->
                val mapped = mapObjects(imageProxy, objects)
                onDetections(FrameDetections(mapped))
            }
            .addOnFailureListener {
            }
            .addOnCompleteListener {
                isProcessing.set(false)
                imageProxy.close()
            }
    }

    private fun mapObjects(imageProxy: ImageProxy, objects: List<DetectedObject>): List<MappedDetection> {
        val outputTransform = outputTransformProvider() ?: return emptyList()

        val source = ImageProxyTransformFactory()
            .apply { isUsingRotationDegrees = true }
            .getOutputTransform(imageProxy)

        val coordinateTransform = CoordinateTransform(source, outputTransform)

        return objects.mapNotNull { obj ->
            val bbox = obj.boundingBox
            if (bbox.width() <= 0 || bbox.height() <= 0) return@mapNotNull null

            val rectF = RectF(bbox)
            coordinateTransform.mapRect(rectF)

            val rect = Rect(
                left = rectF.left,
                top = rectF.top,
                right = rectF.right,
                bottom = rectF.bottom
            )

            val label = obj.labels.firstOrNull()?.text
            val fingerprint = FingerprintUtils.dHash64(imageProxy, bbox)

            MappedDetection(
                rect = rect,
                label = label,
                trackingId = obj.trackingId,
                fingerprint64 = fingerprint
            )
        }
    }
}

data class FrameDetections(
    val items: List<MappedDetection>
)

