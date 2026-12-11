package com.gymform.trainer.pose

/**
 * Pure Kotlin representation of a detected 3D body landmark with visibility confidence.
 * Keeps biomechanics analysis decoupled from Android/MediaPipe classes for unit testing.
 */
data class PosePoint(
    val x: Float,
    val y: Float,
    val z: Float = 0f,
    val visibility: Float = 1f
)

/**
 * Snapshot of a single detected pose frame along with the analyzed image dimensions.
 */
data class PoseFrame(
    val landmarks: List<PosePoint>,
    val imageWidth: Int,
    val imageHeight: Int,
    val timestampMs: Long
)
