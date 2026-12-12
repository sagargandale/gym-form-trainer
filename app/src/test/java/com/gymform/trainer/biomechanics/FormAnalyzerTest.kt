package com.gymform.trainer.biomechanics

import com.gymform.trainer.pose.PoseFrame
import com.gymform.trainer.pose.PosePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun `side selection sticks to current side when visibility is close`() {
        val pts = emptyPoseLandmarks()
        // Right side marginally more visible than left, within the hysteresis margin.
        listOf(
            LandmarkIndex.LEFT_SHOULDER, LandmarkIndex.LEFT_ELBOW,
            LandmarkIndex.LEFT_WRIST, LandmarkIndex.LEFT_HIP
        ).forEach { pts[it] = pts[it].copy(visibility = 0.80f) }
        listOf(
            LandmarkIndex.RIGHT_SHOULDER, LandmarkIndex.RIGHT_ELBOW,
            LandmarkIndex.RIGHT_WRIST, LandmarkIndex.RIGHT_HIP
        ).forEach { pts[it] = pts[it].copy(visibility = 0.88f) }

        val fresh = PoseGeometry.pickVisibleSide(pts, useUpperOnly = true)
        assertEquals(BodySide.RIGHT, fresh.side)

        val sticky = PoseGeometry.pickVisibleSide(pts, useUpperOnly = true, preferred = BodySide.LEFT)
        assertEquals(BodySide.LEFT, sticky.side)
    }

    @Test
    fun `side selection switches when the other side is clearly better`() {
        val pts = emptyPoseLandmarks()
        listOf(
            LandmarkIndex.LEFT_SHOULDER, LandmarkIndex.LEFT_ELBOW,
            LandmarkIndex.LEFT_WRIST, LandmarkIndex.LEFT_HIP
        ).forEach { pts[it] = pts[it].copy(visibility = 0.30f) }

        val side = PoseGeometry.pickVisibleSide(pts, useUpperOnly = true, preferred = BodySide.LEFT)
        assertEquals(BodySide.RIGHT, side.side)
    }

    @Test
    fun `smoothing responds the same regardless of frame rate`() {
        fun angleAfterStep(frameIntervalMs: Long, frames: Int): Float {
            val analyzer = FormAnalyzer(ExerciseType.SQUAT)
            var ts = 0L
            repeat(30) {
                analyzer.analyze(squatFrame(kneeAngleDeg = 175f, torsoLeanDeg = 10f, ts = ts))
                ts += frameIntervalMs
            }
            var state = FormAnalysisState()
            repeat(frames) {
                state = analyzer.analyze(squatFrame(kneeAngleDeg = 90f, torsoLeanDeg = 10f, ts = ts))
                ts += frameIntervalMs
            }
            return state.primaryAngleDeg ?: error("no angle")
        }

        // Both cover ~200 ms of wall-clock time after the step.
        val at30fps = angleAfterStep(frameIntervalMs = 33L, frames = 6)
        val at10fps = angleAfterStep(frameIntervalMs = 100L, frames = 2)
        assertEquals(at30fps, at10fps, 2.5f)
    }

    @Test
    fun `rep abandoned when tracking is lost mid rep does not count later`() {
        val analyzer = FormAnalyzer(ExerciseType.SQUAT)
        var ts = 0L
        repeat(6) { analyzer.analyze(squatFrame(175f, 10f, ts)); ts += 50 }
        repeat(10) { analyzer.analyze(squatFrame(88f, 15f, ts)); ts += 50 }

        // Person walks out of frame for 2 seconds.
        repeat(40) {
            analyzer.analyze(PoseFrame(emptyList(), 480, 640, ts))
            ts += 50
        }

        var state = FormAnalysisState()
        repeat(10) { state = analyzer.analyze(squatFrame(175f, 10f, ts)); ts += 50 }
        assertEquals(0, state.repCount)
    }

    @Test
    fun `brief tracking dropout does not discard an in-progress rep`() {
        val analyzer = FormAnalyzer(ExerciseType.SQUAT)
        var ts = 0L
        repeat(6) { analyzer.analyze(squatFrame(175f, 10f, ts)); ts += 50 }
        repeat(10) { analyzer.analyze(squatFrame(88f, 15f, ts)); ts += 50 }

        // ~300 ms dropout, well under the reset window.
        repeat(6) {
            analyzer.analyze(PoseFrame(emptyList(), 480, 640, ts))
            ts += 50
        }

        var state = FormAnalysisState()
        repeat(10) { state = analyzer.analyze(squatFrame(175f, 10f, ts)); ts += 50 }
        assertEquals(1, state.repCount)
    }

    @Test
    fun `clean rep count excludes reps with flagged form faults`() {
        val analyzer = FormAnalyzer(ExerciseType.SQUAT)
        var ts = 0L
        fun hold(knee: Float, lean: Float, frames: Int): FormAnalysisState {
            var st = FormAnalysisState()
            repeat(frames) { st = analyzer.analyze(squatFrame(knee, lean, ts)); ts += 50 }
            return st
        }

        hold(175f, 10f, 6)
        hold(88f, 15f, 10)
        val afterClean = hold(175f, 10f, 10)
        assertEquals(1, afterClean.repCount)
        assertEquals(1, afterClean.cleanRepCount)

        hold(88f, 55f, 10) // too much forward lean at the bottom
        val afterFaulty = hold(175f, 10f, 10)
        assertEquals(2, afterFaulty.repCount)
        assertEquals(1, afterFaulty.cleanRepCount)
    }

    @Test
    fun `landmarks outside the camera frame are treated as not visible`() {
        val analyzer = FormAnalyzer(ExerciseType.SQUAT)
        val inFrame = squatFrame(kneeAngleDeg = 175f, torsoLeanDeg = 10f, ts = 0L)
        assertTrue(analyzer.analyze(inFrame).bodyVisible)

        val pts = inFrame.landmarks.toMutableList()
        pts[LandmarkIndex.LEFT_ANKLE] = pts[LandmarkIndex.LEFT_ANKLE].copy(y = 1.4f)
        val state = FormAnalyzer(ExerciseType.SQUAT).analyze(inFrame.copy(landmarks = pts))
        assertFalse(state.bodyVisible)
    }

    @Test
    fun `analyzer tolerates concurrent frames and exercise changes`() {
        val analyzer = FormAnalyzer(ExerciseType.SQUAT)
        val failure = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
        val frames = Thread {
            try {
                repeat(5000) { i ->
                    analyzer.analyze(squatFrame(if (i % 2 == 0) 175f else 90f, 10f, i * 33L))
                }
            } catch (t: Throwable) { failure.set(t) }
        }
        val switcher = Thread {
            try {
                repeat(2000) { i ->
                    analyzer.setExercise(if (i % 2 == 0) ExerciseType.WALL_SIT else ExerciseType.SQUAT)
                    analyzer.resetSession()
                }
            } catch (t: Throwable) { failure.set(t) }
        }
        frames.start(); switcher.start(); frames.join(); switcher.join()
        assertEquals(null, failure.get())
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
