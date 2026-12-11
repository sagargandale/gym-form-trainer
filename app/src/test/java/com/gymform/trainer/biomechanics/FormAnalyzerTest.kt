package com.gymform.trainer.biomechanics

import com.gymform.trainer.pose.PoseFrame
import com.gymform.trainer.pose.PosePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormAnalyzerTest {

    @Test
    fun `every muscle group contains exactly 10 exercises`() {
        assertEquals(6, MuscleGroup.entries.size)
        MuscleGroup.entries.forEach { group ->
            assertEquals(
                "Expected 10 exercises for ${group.displayName}",
                10,
                ExerciseType.forMuscleGroup(group).size
            )
        }
        assertEquals(60, ExerciseType.entries.size)
    }

    @Test
    fun `jointAngleDeg computes 90 and 180 degree angles accurately`() {
        val straight = PoseGeometry.jointAngleDeg(
            PosePoint(0f, 0f),
            PosePoint(0f, 1f),
            PosePoint(0f, 2f)
        )
        assertEquals(180f, straight, 0.5f)

        val rightAngle = PoseGeometry.jointAngleDeg(
            PosePoint(0f, 0f),
            PosePoint(0f, 1f),
            PosePoint(1f, 1f)
        )
        assertEquals(90f, rightAngle, 0.5f)
    }

    @Test
    fun `squat analyzer counts a clean full-depth rep`() {
        val analyzer = FormAnalyzer(ExerciseType.SQUAT)

        repeat(6) { idx ->
            analyzer.analyze(squatFrame(kneeAngleDeg = 175f, torsoLeanDeg = 10f, ts = idx * 50L))
        }

        var bottomState = FormAnalysisState()
        repeat(10) { idx ->
            bottomState = analyzer.analyze(
                squatFrame(kneeAngleDeg = 88f, torsoLeanDeg = 18f, ts = 300L + idx * 50L)
            )
        }
        assertEquals(FeedbackSeverity.GOOD, bottomState.feedbackSeverity)

        var endState = FormAnalysisState()
        repeat(10) { idx ->
            endState = analyzer.analyze(
                squatFrame(kneeAngleDeg = 175f, torsoLeanDeg = 10f, ts = 900L + idx * 50L)
            )
        }

        assertEquals(1, endState.repCount)
        assertEquals(FeedbackSeverity.GOOD, endState.feedbackSeverity)
    }

    @Test
    fun `squat analyzer flags shallow rep without counting`() {
        val analyzer = FormAnalyzer(ExerciseType.SQUAT)

        repeat(6) { idx ->
            analyzer.analyze(squatFrame(kneeAngleDeg = 175f, torsoLeanDeg = 10f, ts = idx * 50L))
        }
        repeat(10) { idx ->
            analyzer.analyze(squatFrame(kneeAngleDeg = 128f, torsoLeanDeg = 15f, ts = 300L + idx * 50L))
        }
        var endState = FormAnalysisState()
        repeat(10) { idx ->
            endState = analyzer.analyze(
                squatFrame(kneeAngleDeg = 175f, torsoLeanDeg = 10f, ts = 900L + idx * 50L)
            )
        }

        assertEquals(0, endState.repCount)
        assertEquals(FeedbackSeverity.WARNING, endState.feedbackSeverity)
        assertTrue(endState.feedbackMessage.contains("shallow", ignoreCase = true))
    }

    @Test
    fun `squat analyzer detects excessive forward torso lean`() {
        val analyzer = FormAnalyzer(ExerciseType.SQUAT)
        var state = FormAnalysisState()

        repeat(10) { idx ->
            state = analyzer.analyze(
                squatFrame(kneeAngleDeg = 95f, torsoLeanDeg = 55f, ts = idx * 50L)
            )
        }

        assertEquals(FeedbackSeverity.CORRECTION, state.feedbackSeverity)
        assertTrue(state.feedbackMessage.contains("chest", ignoreCase = true))
    }

    @Test
    fun `wall sit analyzer accumulates hold seconds only at 90 degrees upright`() {
        val analyzer = FormAnalyzer(ExerciseType.WALL_SIT)

        var goodState = FormAnalysisState()
        for (i in 0..11) {
            goodState = analyzer.analyze(squatFrame(kneeAngleDeg = 90f, torsoLeanDeg = 4f, ts = i * 200L))
        }
        assertEquals(FeedbackSeverity.GOOD, goodState.feedbackSeverity)
        assertEquals(2, goodState.holdSeconds)

        var highState = FormAnalysisState()
        for (i in 12..20) {
            highState = analyzer.analyze(squatFrame(kneeAngleDeg = 145f, torsoLeanDeg = 4f, ts = i * 200L))
        }
        assertEquals(FeedbackSeverity.WARNING, highState.feedbackSeverity)
        assertEquals(2, highState.holdSeconds)
    }

    @Test
    fun `push up analyzer detects sagging hips`() {
        val analyzer = FormAnalyzer(ExerciseType.PUSH_UP)
        var state = FormAnalysisState()

        repeat(8) { idx ->
            state = analyzer.analyze(pushUpFrame(elbowAngleDeg = 120f, hipSagY = 0.14f, ts = idx * 50L))
        }

        assertEquals(FeedbackSeverity.CORRECTION, state.feedbackSeverity)
        assertTrue(state.feedbackMessage.contains("hips", ignoreCase = true))
    }

    @Test
    fun `pike push up flags flat hips and rewards inverted pike`() {
        val analyzer = FormAnalyzer(ExerciseType.PIKE_PUSH_UP)
        var flatState = FormAnalysisState()

        repeat(8) { idx ->
            flatState = analyzer.analyze(pushUpFrame(elbowAngleDeg = 130f, hipSagY = 0.0f, ts = idx * 50L))
        }
        assertEquals(FeedbackSeverity.CORRECTION, flatState.feedbackSeverity)
        assertTrue(flatState.feedbackMessage.contains("pike", ignoreCase = true))

        analyzer.resetSession()
        var pikeState = FormAnalysisState()
        repeat(8) { idx ->
            pikeState = analyzer.analyze(pushUpFrame(elbowAngleDeg = 130f, hipSagY = -0.25f, ts = 500L + idx * 50L))
        }
        assertEquals(FeedbackSeverity.INFO, pikeState.feedbackSeverity)
    }

    private fun emptyPoseLandmarks(): MutableList<PosePoint> =
        MutableList(33) { PosePoint(0.5f, 0.5f, 0f, visibility = 0.99f) }

    private fun squatFrame(kneeAngleDeg: Float, torsoLeanDeg: Float, ts: Long): PoseFrame {
        val pts = emptyPoseLandmarks()
        val ankle = PosePoint(0.50f, 0.85f, 0f, 0.99f)
        val knee = PosePoint(0.55f, 0.65f, 0f, 0.99f)

        val kaX = ankle.x - knee.x
        val kaY = ankle.y - knee.y
        val baseAngle = kotlin.math.atan2(kaY.toDouble(), kaX.toDouble())
        val targetRad = baseAngle - Math.toRadians(kneeAngleDeg.toDouble())
        val thighLen = 0.22
        val hip = PosePoint(
            x = (knee.x + thighLen * kotlin.math.cos(targetRad)).toFloat(),
            y = (knee.y + thighLen * kotlin.math.sin(targetRad)).toFloat(),
            visibility = 0.99f
        )

        val leanRad = Math.toRadians(torsoLeanDeg.toDouble())
        val torsoLen = 0.25
        val shoulder = PosePoint(
            x = (hip.x + torsoLen * kotlin.math.sin(leanRad)).toFloat(),
            y = (hip.y - torsoLen * kotlin.math.cos(leanRad)).toFloat(),
            visibility = 0.99f
        )

        pts[LandmarkIndex.LEFT_SHOULDER] = shoulder
        pts[LandmarkIndex.LEFT_HIP] = hip
        pts[LandmarkIndex.LEFT_KNEE] = knee
        pts[LandmarkIndex.LEFT_ANKLE] = ankle
        pts[LandmarkIndex.RIGHT_SHOULDER] = shoulder.copy(visibility = 0.2f)
        pts[LandmarkIndex.RIGHT_HIP] = hip.copy(visibility = 0.2f)
        pts[LandmarkIndex.RIGHT_KNEE] = knee.copy(visibility = 0.2f)
        pts[LandmarkIndex.RIGHT_ANKLE] = ankle.copy(visibility = 0.2f)

        return PoseFrame(pts, imageWidth = 480, imageHeight = 640, timestampMs = ts)
    }

    private fun pushUpFrame(elbowAngleDeg: Float, hipSagY: Float, ts: Long): PoseFrame {
        val pts = emptyPoseLandmarks()
        val shoulder = PosePoint(0.25f, 0.55f, 0f, 0.99f)
        val hip = PosePoint(0.52f, 0.55f + hipSagY, 0f, 0.99f)
        val ankle = PosePoint(0.80f, 0.55f, 0f, 0.99f)

        val elbow = PosePoint(0.22f, 0.70f, 0f, 0.99f)
        val esAngle = kotlin.math.atan2((shoulder.y - elbow.y).toDouble(), (shoulder.x - elbow.x).toDouble())
        val wristRad = esAngle + Math.toRadians(elbowAngleDeg.toDouble())
        val wrist = PosePoint(
            x = (elbow.x + 0.14 * kotlin.math.cos(wristRad)).toFloat(),
            y = (elbow.y + 0.14 * kotlin.math.sin(wristRad)).toFloat(),
            visibility = 0.99f
        )

        pts[LandmarkIndex.LEFT_SHOULDER] = shoulder
        pts[LandmarkIndex.LEFT_ELBOW] = elbow
        pts[LandmarkIndex.LEFT_WRIST] = wrist
        pts[LandmarkIndex.LEFT_HIP] = hip
        pts[LandmarkIndex.LEFT_ANKLE] = ankle
        pts[LandmarkIndex.RIGHT_SHOULDER] = shoulder.copy(visibility = 0.2f)
        pts[LandmarkIndex.RIGHT_ELBOW] = elbow.copy(visibility = 0.2f)
        pts[LandmarkIndex.RIGHT_WRIST] = wrist.copy(visibility = 0.2f)
        pts[LandmarkIndex.RIGHT_HIP] = hip.copy(visibility = 0.2f)
        pts[LandmarkIndex.RIGHT_ANKLE] = ankle.copy(visibility = 0.2f)

        return PoseFrame(pts, imageWidth = 640, imageHeight = 480, timestampMs = ts)
    }
}
