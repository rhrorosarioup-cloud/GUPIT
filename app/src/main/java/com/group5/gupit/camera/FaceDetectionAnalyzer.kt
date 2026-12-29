package com.group5.gupit.camera

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions

/**
 * Represents the on-device ML Kit face detection state for a single camera frame.
 */
enum class FaceDetectionStatus {
    NoFace,
    SingleFaceReady,
    MultipleFaces
}

/**
 * CameraX [ImageAnalysis.Analyzer] powered by ML Kit Face Detection in fast mode.
 */
class FaceDetectionAnalyzer(
    private val onStatusChanged: (FaceDetectionStatus) -> Unit
) : ImageAnalysis.Analyzer {

    private val options = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
        .setMinFaceSize(0.15f)
        .build()

    private val detector = FaceDetection.getClient(options)

    @Volatile
    private var isClosed = false

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        if (isClosed) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val inputImage = InputImage.fromMediaImage(
            mediaImage,
            imageProxy.imageInfo.rotationDegrees
        )

        detector.process(inputImage)
            .addOnSuccessListener { faces ->
                if (!isClosed) {
                    val status = when {
                        faces.isEmpty() -> FaceDetectionStatus.NoFace
                        faces.size == 1 -> FaceDetectionStatus.SingleFaceReady
                        else -> FaceDetectionStatus.MultipleFaces
                    }
                    onStatusChanged(status)
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    /**
     * Releases the underlying ML Kit face detector resources.
     */
    fun close() {
        if (!isClosed) {
            isClosed = true
            detector.close()
        }
    }
}
