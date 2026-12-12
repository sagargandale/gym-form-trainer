package com.gymform.trainer.biomechanics

import com.gymform.trainer.pose.PosePoint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max

/**
 * MediaPipe BlazePose 33-landmark index constants and geometry utilities.
 */
object LandmarkIndex {
    const val NOSE = 0
    const val LEFT_EYE = 2
    const val RIGHT_EYE = 5
    const val LEFT_EAR = 7
    const val RIGHT_EAR = 8

    const val LEFT_SHOULDER = 11
    const val RIGHT_SHOULDER = 12
    const val LEFT_ELBOW = 13
    const val RIGHT_ELBOW = 14
    const val LEFT_WRIST = 15
    const val RIGHT_WRIST = 16

    const val LEFT_HIP = 23
    const val RIGHT_HIP = 24
    const val LEFT_KNEE = 25
    const val RIGHT_KNEE = 26
    const val LEFT_ANKLE = 27
    const val RIGHT_ANKLE = 28
    const val LEFT_HEEL = 29
    const val RIGHT_HEEL = 30
    const val LEFT_FOOT_INDEX = 31
    const val RIGHT_FOOT_INDEX = 32

    val SKELETON_CONNECTIONS: List<Pair<Int, Int>> = listOf(
        LEFT_SHOULDER to RIGHT_SHOULDER,
        LEFT_SHOULDER to LEFT_ELBOW,
        LEFT_ELBOW to LEFT_WRIST,
        RIGHT_SHOULDER to RIGHT_ELBOW,
        RIGHT_ELBOW to RIGHT_WRIST,
        LEFT_SHOULDER to LEFT_HIP,
        RIGHT_SHOULDER to RIGHT_HIP,
        LEFT_HIP to RIGHT_HIP,
        LEFT_HIP to LEFT_KNEE,
        LEFT_KNEE to LEFT_ANKLE,
        RIGHT_HIP to RIGHT_KNEE,
        RIGHT_KNEE to RIGHT_ANKLE,
        LEFT_ANKLE to LEFT_HEEL,
        LEFT_HEEL to LEFT_FOOT_INDEX,
        RIGHT_ANKLE to RIGHT_HEEL,
        RIGHT_HEEL to RIGHT_FOOT_INDEX
    )
}

enum class BodySide { LEFT, RIGHT }

data class SideLandmarks(
    val side: BodySide,
    val shoulderIdx: Int,
    val elbowIdx: Int,
    val wristIdx: Int,
    val hipIdx: Int,
    val kneeIdx: Int,
    val ankleIdx: Int
)

object PoseGeometry {

    private const val MIN_VISIBILITY = 0.45f

    /** Extra visibility the other side needs before the analyzer abandons its current side. */
    private const val SIDE_SWITCH_MARGIN = 0.15

    /** Landmarks may sit slightly outside the image; beyond this they're extrapolated guesses. */
    private const val FRAME_EDGE_TOLERANCE = 0.02f

    /**
     * Returns the interior angle (0..180 degrees) at vertex [b] formed by segments b->a and b->c.
     */
    fun jointAngleDeg(a: PosePoint, b: PosePoint, c: PosePoint): Float {
        val baX = a.x - b.x
        val baY = a.y - b.y
        val bcX = c.x - b.x
        val bcY = c.y - b.y

        val radians = atan2(bcY, bcX) - atan2(baY, baX)
        var degrees = abs(Math.toDegrees(radians.toDouble())).toFloat()
        if (degrees > 180f) {
            degrees = 360f - degrees
        }
        return degrees
    }

    /**
     * Returns the acute angle (0..90 degrees) of the segment [top]->[bottom] relative to true vertical.
     * 0° means perfectly upright; higher values mean forward/backward lean.
     */
    fun verticalTiltDeg(top: PosePoint, bottom: PosePoint): Float {
        val dx = abs(top.x - bottom.x)
        val dy = max(abs(bottom.y - top.y), 0.0001f)
        return Math.toDegrees(atan2(dx.toDouble(), dy.toDouble())).toFloat()
    }

    /**
     * Measures whether a middle point [mid] sags below or pikes above the straight line
     * connecting [start] and [end]. Positive means sagging downward (image Y increases downward).
     */
    fun signedVerticalDeviationFromLine(
        start: PosePoint,
        mid: PosePoint,
        end: PosePoint
    ): Float {
        val dx = end.x - start.x
        val t = if (abs(dx) > 0.001f) {
            ((mid.x - start.x) / dx).coerceIn(0f, 1f)
        } else {
            0.5f
        }
        val expectedY = start.y + t * (end.y - start.y)
        return mid.y - expectedY
    }

    /**
     * Chooses whichever side of the body (left or right) has higher average landmark visibility
     * for the indices needed by an exercise.
     */
    fun pickVisibleSide(
        landmarks: List<PosePoint>,
        useUpperOnly: Boolean = false,
        preferred: BodySide? = null
    ): SideLandmarks {
        val leftIndices = if (useUpperOnly) {
            listOf(
                LandmarkIndex.LEFT_SHOULDER,
                LandmarkIndex.LEFT_ELBOW,
                LandmarkIndex.LEFT_WRIST,
                LandmarkIndex.LEFT_HIP
            )
        } else {
            listOf(
                LandmarkIndex.LEFT_SHOULDER,
                LandmarkIndex.LEFT_HIP,
                LandmarkIndex.LEFT_KNEE,
                LandmarkIndex.LEFT_ANKLE
            )
        }
        val rightIndices = if (useUpperOnly) {
            listOf(
                LandmarkIndex.RIGHT_SHOULDER,
                LandmarkIndex.RIGHT_ELBOW,
                LandmarkIndex.RIGHT_WRIST,
                LandmarkIndex.RIGHT_HIP
            )
        } else {
            listOf(
                LandmarkIndex.RIGHT_SHOULDER,
                LandmarkIndex.RIGHT_HIP,
                LandmarkIndex.RIGHT_KNEE,
                LandmarkIndex.RIGHT_ANKLE
            )
        }

        val leftScore = leftIndices.mapNotNull { landmarks.getOrNull(it)?.visibility }.average()
        val rightScore = rightIndices.mapNotNull { landmarks.getOrNull(it)?.visibility }.average()

        // Hysteresis: when both sides are about equally visible, keep the previously chosen side so
        // the analyzed limb doesn't flip frame-to-frame (which makes angles jump and can fake reps).
        val useLeft = when {
            preferred == BodySide.LEFT && leftScore >= rightScore - SIDE_SWITCH_MARGIN -> true
            preferred == BodySide.RIGHT && rightScore >= leftScore - SIDE_SWITCH_MARGIN -> false
            else -> leftScore >= rightScore
        }

        return if (useLeft) {
            SideLandmarks(
                side = BodySide.LEFT,
                shoulderIdx = LandmarkIndex.LEFT_SHOULDER,
                elbowIdx = LandmarkIndex.LEFT_ELBOW,
                wristIdx = LandmarkIndex.LEFT_WRIST,
                hipIdx = LandmarkIndex.LEFT_HIP,
                kneeIdx = LandmarkIndex.LEFT_KNEE,
                ankleIdx = LandmarkIndex.LEFT_ANKLE
            )
        } else {
            SideLandmarks(
                side = BodySide.RIGHT,
                shoulderIdx = LandmarkIndex.RIGHT_SHOULDER,
                elbowIdx = LandmarkIndex.RIGHT_ELBOW,
                wristIdx = LandmarkIndex.RIGHT_WRIST,
                hipIdx = LandmarkIndex.RIGHT_HIP,
                kneeIdx = LandmarkIndex.RIGHT_KNEE,
                ankleIdx = LandmarkIndex.RIGHT_ANKLE
            )
        }
    }

    fun areVisible(landmarks: List<PosePoint>, vararg indices: Int): Boolean {
        if (landmarks.size <= LandmarkIndex.RIGHT_FOOT_INDEX) return false
        return indices.all { idx ->
            val point = landmarks.getOrNull(idx) ?: return@all false
            point.visibility >= MIN_VISIBILITY && isInsideFrame(point)
        }
    }

    /** True when a normalized landmark lies within the camera frame (with a small tolerance). */
    fun isInsideFrame(point: PosePoint): Boolean =
        point.x in -FRAME_EDGE_TOLERANCE..(1f + FRAME_EDGE_TOLERANCE) &&
            point.y in -FRAME_EDGE_TOLERANCE..(1f + FRAME_EDGE_TOLERANCE)
}
