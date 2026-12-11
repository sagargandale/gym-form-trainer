package com.gymform.trainer.pose

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult

/**
 * Wraps MediaPipe's [PoseLandmarker] in [RunningMode.LIVE_STREAM] mode.
 * Attempts GPU acceleration first and falls back to CPU on unsupported devices or emulators.
 */
class PoseLandmarkerHelper(
    private val context: Context,
    private val modelAssetPath: String = DEFAULT_MODEL_PATH,
    private val minDetectionConfidence: Float = 0.55f,
    private val minTrackingConfidence: Float = 0.55f,
    private val minPresenceConfidence: Float = 0.55f,
    private val listener: LandmarkerListener
) {
    interface LandmarkerListener {
        fun onPoseDetected(frame: PoseFrame)
        fun onPoseError(message: String)
    }

    @Volatile
    private var poseLandmarker: PoseLandmarker? = null

    @Volatile
    private var lastTimestampMs: Long = 0L

    @Volatile
    private var isProcessingFrame = false

    init {
        setupPoseLandmarker()
    }

    private fun setupPoseLandmarker() {
        val createdWithGpu = tryCreateLandmarker(Delegate.GPU)
        if (!createdWithGpu) {
            Log.w(TAG, "GPU delegate unavailable; falling back to CPU delegate.")
            val createdWithCpu = tryCreateLandmarker(Delegate.CPU)
            if (!createdWithCpu) {
                listener.onPoseError(
                    "Unable to initialize pose detector. Verify $modelAssetPath is in app/src/main/assets."
                )
            }
        }
    }

    private fun tryCreateLandmarker(delegate: Delegate): Boolean {
        return try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(modelAssetPath)
                .setDelegate(delegate)
                .build()

            val options = PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumPoses(1)
                .setMinPoseDetectionConfidence(minDetectionConfidence)
                .setMinTrackingConfidence(minTrackingConfidence)
                .setMinPosePresenceConfidence(minPresenceConfidence)
                .setResultListener { result, input ->
                    handleResult(result, input)
                }
                .setErrorListener { error ->
                    isProcessingFrame = false
                    listener.onPoseError(error.message ?: "MediaPipe pose detection error")
                }
                .build()

            poseLandmarker = PoseLandmarker.createFromOptions(context, options)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to initialize PoseLandmarker with $delegate: ${t.message}")
            false
        }
    }

    /**
     * Submits a bitmap frame asynchronously. Drops frames while the previous frame is still
     * in flight so camera throughput stays smooth without queuing latency.
     */
    fun detectAsync(bitmap: Bitmap, frameTimeMs: Long) {
        val landmarker = poseLandmarker ?: return
        if (isProcessingFrame) return

        val monotonicTs = synchronized(this) {
            val next = if (frameTimeMs <= lastTimestampMs) lastTimestampMs + 1L else frameTimeMs
            lastTimestampMs = next
            next
        }

        isProcessingFrame = true
        try {
            val mpImage: MPImage = BitmapImageBuilder(bitmap).build()
            landmarker.detectAsync(mpImage, monotonicTs)
        } catch (t: Throwable) {
            isProcessingFrame = false
            listener.onPoseError(t.message ?: "Failed to analyze camera frame")
        }
    }

    private fun handleResult(result: PoseLandmarkerResult, inputImage: MPImage) {
        isProcessingFrame = false
        val firstPose = result.landmarks().firstOrNull()
        val points = if (firstPose != null) {
            firstPose.map { lm ->
                PosePoint(
                    x = lm.x(),
                    y = lm.y(),
                    z = lm.z(),
                    visibility = lm.visibility().orElse(1f)
                )
            }
        } else {
            emptyList()
        }

        listener.onPoseDetected(
            PoseFrame(
                landmarks = points,
                imageWidth = inputImage.width,
                imageHeight = inputImage.height,
                timestampMs = result.timestampMs()
            )
        )
    }

    fun close() {
        try {
            poseLandmarker?.close()
        } catch (_: Throwable) {
        } finally {
            poseLandmarker = null
        }
    }

    companion object {
        private const val TAG = "PoseLandmarkerHelper"
        const val DEFAULT_MODEL_PATH = "pose_landmarker_lite.task"
    }
}
