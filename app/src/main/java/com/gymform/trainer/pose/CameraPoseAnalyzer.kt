package com.gymform.trainer.pose

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy

/**
 * CameraX [ImageAnalysis.Analyzer] that converts incoming RGBA frames into upright,
 * preview-aligned bitmaps and forwards them to [PoseLandmarkerHelper].
 */
class CameraPoseAnalyzer(
    private val poseLandmarkerHelper: PoseLandmarkerHelper,
    @Volatile var isFrontCamera: Boolean = true
) : ImageAnalysis.Analyzer {

    override fun analyze(imageProxy: ImageProxy) {
        val frameTimeMs = SystemClock.uptimeMillis()
        try {
            val rawBitmap = imageProxy.toBitmap()
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees
            val uprightBitmap = transformBitmap(rawBitmap, rotationDegrees, isFrontCamera)
            if (uprightBitmap !== rawBitmap) {
                rawBitmap.recycle()
            }
            poseLandmarkerHelper.detectAsync(uprightBitmap, frameTimeMs)
        } finally {
            imageProxy.close()
        }
    }

    private fun transformBitmap(
        source: Bitmap,
        rotationDegrees: Int,
        mirrorHorizontally: Boolean
    ): Bitmap {
        if (rotationDegrees == 0 && !mirrorHorizontally) return source

        val matrix = Matrix().apply {
            if (rotationDegrees != 0) {
                postRotate(rotationDegrees.toFloat())
            }
            if (mirrorHorizontally) {
                postScale(-1f, 1f, source.width / 2f, source.height / 2f)
            }
        }
        return Bitmap.createBitmap(
            source,
            0,
            0,
            source.width,
            source.height,
            matrix,
            true
        )
    }
}
