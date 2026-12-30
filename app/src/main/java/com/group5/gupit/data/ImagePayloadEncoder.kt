package com.group5.gupit.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Encodes captured portrait files into EXIF-corrected, size-bounded Base64 JPEG payloads.
 */
object ImagePayloadEncoder {
    private const val MAX_DIMENSION_PX = 1024
    private const val PREFERRED_MIN_DIMENSION_PX = 768
    private const val MIN_DIMENSION_PX = 128
    private const val MAX_JPEG_BYTES = 1_048_576 // 1 MiB safety margin under 1.5 MiB backend limit
    private val QUALITY_STEPS = intArrayOf(85, 78, 70, 60)
    private val FALLBACK_SCALE_QUALITY_STEPS = intArrayOf(60, 50)

    /**
     * Decodes [photoFile], applies EXIF orientation, downscales and compresses to JPEG,
     * and returns a Base64-encoded string without line wraps.
     */
    suspend fun encode(photoFile: File): String = withContext(Dispatchers.IO) {
        if (!photoFile.exists() || photoFile.length() <= 0L) {
            throw GupitApiException(
                kind = GupitErrorKind.INVALID_IMAGE,
                userMessage = "Captured photo could not be read. Please retake.",
                retryable = false
            )
        }

        var workingBitmap: Bitmap? = null
        try {
            workingBitmap = decodeWithExifOrientation(photoFile)
            workingBitmap = downscaleIfLargerThan(workingBitmap, MAX_DIMENSION_PX)

            val jpegBytes = compressWithinByteBudget(workingBitmap) { scaled ->
                workingBitmap = scaled
            }

            if (jpegBytes.isEmpty() || jpegBytes.size > MAX_JPEG_BYTES) {
                throw GupitApiException(
                    kind = GupitErrorKind.INVALID_IMAGE,
                    userMessage = "Captured photo is too large to process. Please retake in normal lighting.",
                    retryable = false
                )
            }

            Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GupitApiException) {
            throw e
        } catch (e: OutOfMemoryError) {
            throw GupitApiException(
                kind = GupitErrorKind.INVALID_IMAGE,
                userMessage = "Photo resolution is too high to process. Please retake.",
                retryable = false,
                cause = e
            )
        } catch (e: Exception) {
            throw GupitApiException(
                kind = GupitErrorKind.INVALID_IMAGE,
                userMessage = "Could not prepare photo for analysis. Please retake.",
                retryable = false,
                cause = e
            )
        } finally {
            workingBitmap?.let { bitmap ->
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    private fun decodeWithExifOrientation(photoFile: File): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(photoFile.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw GupitApiException(
                kind = GupitErrorKind.INVALID_IMAGE,
                userMessage = "Captured photo is corrupted. Please retake.",
                retryable = false
            )
        }

        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (maxSide / (sampleSize * 2) >= MAX_DIMENSION_PX) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(photoFile.absolutePath, decodeOptions)
            ?: throw GupitApiException(
                kind = GupitErrorKind.INVALID_IMAGE,
                userMessage = "Captured photo could not be decoded. Please retake.",
                retryable = false
            )

        val orientation = ExifInterface(photoFile.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
        val matrix = buildExifMatrix(orientation)
        if (matrix.isIdentity) {
            return decoded
        }

        return try {
            val rotated = Bitmap.createBitmap(
                decoded,
                0,
                0,
                decoded.width,
                decoded.height,
                matrix,
                true
            )
            if (rotated !== decoded && !decoded.isRecycled) {
                decoded.recycle()
            }
            rotated
        } catch (t: Throwable) {
            if (!decoded.isRecycled) {
                decoded.recycle()
            }
            throw t
        }
    }

    private fun buildExifMatrix(orientation: Int): Matrix = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                postRotate(90f)
                postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                postRotate(270f)
                postScale(-1f, 1f)
            }
            else -> Unit
        }
    }

    private fun downscaleIfLargerThan(source: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = maxOf(source.width, source.height)
        if (maxSide <= maxDimension) {
            return source
        }
        val scale = maxDimension.toFloat() / maxSide.toFloat()
        val targetWidth = (source.width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (source.height * scale).roundToInt().coerceAtLeast(1)
        return scaleAndRecycle(source, targetWidth, targetHeight)
    }

    private fun compressWithinByteBudget(
        initialBitmap: Bitmap,
        onBitmapReplaced: (Bitmap) -> Unit
    ): ByteArray {
        var current = initialBitmap
        val stream = ByteArrayOutputStream()

        for (quality in QUALITY_STEPS) {
            val bytes = compressJpeg(current, quality, stream)
            if (bytes.size <= MAX_JPEG_BYTES) {
                return bytes
            }
        }

        var latestBytes = ByteArray(0)
        if (maxOf(current.width, current.height) > PREFERRED_MIN_DIMENSION_PX) {
            current = downscaleIfLargerThan(current, PREFERRED_MIN_DIMENSION_PX)
            onBitmapReplaced(current)
            for (quality in QUALITY_STEPS) {
                latestBytes = compressJpeg(current, quality, stream)
                if (latestBytes.size <= MAX_JPEG_BYTES) {
                    return latestBytes
                }
            }
        }

        repeat(4) {
            val minSide = minOf(current.width, current.height)
            if (minSide <= MIN_DIMENSION_PX) {
                return latestBytes
            }
            val nextWidth = (current.width * 0.75f).roundToInt().coerceAtLeast(MIN_DIMENSION_PX)
            val nextHeight = (current.height * 0.75f).roundToInt().coerceAtLeast(MIN_DIMENSION_PX)
            current = scaleAndRecycle(current, nextWidth, nextHeight)
            onBitmapReplaced(current)

            for (quality in FALLBACK_SCALE_QUALITY_STEPS) {
                latestBytes = compressJpeg(current, quality, stream)
                if (latestBytes.size <= MAX_JPEG_BYTES) {
                    return latestBytes
                }
            }
        }

        return latestBytes
    }

    private fun scaleAndRecycle(source: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        return try {
            val scaled = Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
            if (scaled !== source && !source.isRecycled) {
                source.recycle()
            }
            scaled
        } catch (t: Throwable) {
            if (!source.isRecycled) {
                source.recycle()
            }
            throw t
        }
    }

    private fun compressJpeg(
        bitmap: Bitmap,
        quality: Int,
        buffer: ByteArrayOutputStream
    ): ByteArray {
        buffer.reset()
        val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, quality, buffer)
        if (!ok) {
            throw GupitApiException(
                kind = GupitErrorKind.INVALID_IMAGE,
                userMessage = "Failed to compress captured photo. Please retake.",
                retryable = false
            )
        }
        return buffer.toByteArray()
    }
}
