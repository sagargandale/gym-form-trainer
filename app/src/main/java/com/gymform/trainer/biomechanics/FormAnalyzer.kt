package com.gymform.trainer.biomechanics

import com.gymform.trainer.pose.PoseFrame
import com.gymform.trainer.pose.PosePoint
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Stateful real-time biomechanics analyzer supporting 6 muscle groups (60 exercises).
 * Evaluates form via parameterized movement patterns, smooths joint angles with EMA,
 * counts reps or isometric hold seconds, and generates targeted coaching cues.
 */
class FormAnalyzer(
    initialExercise: ExerciseType = ExerciseType.PUSH_UP
) {
    // Thread-safety: frames arrive on the MediaPipe result thread while exercise changes and
    // resets come from the UI thread, so every public entry point is synchronized.
    private enum class RepPhase {
        IDLE,
        ACTIVE,
        PEAK_REACHED
    }

    @Volatile
    var currentExercise: ExerciseType = initialExercise
        private set

    private var repCount = 0
    private var cleanRepCount = 0
    private var repPhase = RepPhase.IDLE
    private var hadFormFaultInRep = false
    private var lastFeedbackMessage = ""
    private var lastSeverity = FeedbackSeverity.INFO

    private var smoothedPrimaryAngle: Float? = null
    private var smoothedSecondaryAngle: Float? = null

    private var holdAccumulatedMs = 0L
    private var lastHoldTimestampMs: Long? = null

    // Side locking, frame timing and tracking-loss bookkeeping
    private var lockedSide: BodySide? = null
    private var lastFrameTimestampMs: Long? = null
    private var frameDtMs: Float = DEFAULT_FRAME_DT_MS
    private var lastTrackedTimestampMs: Long? = null

    @Synchronized
    fun setExercise(exercise: ExerciseType) {
        if (currentExercise != exercise) {
            currentExercise = exercise
            resetSession()
        }
    }

    @Synchronized
    fun resetSession() {
        repCount = 0
        cleanRepCount = 0
        repPhase = RepPhase.IDLE
        hadFormFaultInRep = false
        lastFeedbackMessage = ""
        lastSeverity = FeedbackSeverity.INFO
        smoothedPrimaryAngle = null
        smoothedSecondaryAngle = null
        holdAccumulatedMs = 0L
        lastHoldTimestampMs = null
        lockedSide = null
        lastFrameTimestampMs = null
        frameDtMs = DEFAULT_FRAME_DT_MS
        lastTrackedTimestampMs = null
    }

    @Synchronized
    fun analyze(frame: PoseFrame): FormAnalysisState {
        updateFrameTiming(frame.timestampMs)
        val state = analyzeFrame(frame)
        noteTracking(state.bodyVisible, frame.timestampMs)
        return state
    }

    private fun analyzeFrame(frame: PoseFrame): FormAnalysisState {
        if (frame.landmarks.isEmpty()) {
            lastHoldTimestampMs = null
            return FormAnalysisState(
                exercise = currentExercise,
                repCount = repCount,
                cleanRepCount = cleanRepCount,
                holdSeconds = (holdAccumulatedMs / 1000L).toInt(),
                phaseLabel = "Searching...",
                feedbackSeverity = FeedbackSeverity.INFO,
                feedbackMessage = "Step into frame — keep target joints visible",
                bodyVisible = false
            )
        }

        val lm = frame.landmarks
        return when (currentExercise.pattern) {
            MovementPattern.PUSH_UP_LINE -> analyzePushUpLine(lm)
            MovementPattern.PRESS_LOCKOUT -> analyzePressLockout(lm)
            MovementPattern.CURL_OR_ROW_FLEXION -> analyzeCurlOrRow(lm)
            MovementPattern.ARM_RAISE_FLY -> analyzeArmRaiseOrFly(lm)
            MovementPattern.SQUAT_OR_LUNGE -> analyzeSquatOrLunge(lm)
            MovementPattern.HIP_HINGE -> analyzeHipHinge(lm)
            MovementPattern.ISOMETRIC_HOLD -> analyzeIsometricHold(lm, frame.timestampMs)
        }
    }

    // -------------------------------------------------------------------------
    // 1. Push-Up Variants (Push-Up, Incline, Decline, Diamond)
    // -------------------------------------------------------------------------
    private fun analyzePushUpLine(landmarks: List<PosePoint>): FormAnalysisState {
        val side = pickSide(landmarks, useUpperOnly = false)
        if (!PoseGeometry.areVisible(landmarks, side.shoulderIdx, side.elbowIdx, side.wristIdx, side.hipIdx, side.ankleIdx)) {
            return missingKeyJointsState("Show full body from side: shoulders to ankles")
        }

        val shoulder = landmarks[side.shoulderIdx]
        val elbow = landmarks[side.elbowIdx]
        val wrist = landmarks[side.wristIdx]
        val hip = landmarks[side.hipIdx]
        val ankle = landmarks[side.ankleIdx]

        val elbowAngle = smoothPrimary(PoseGeometry.jointAngleDeg(shoulder, elbow, wrist))
        val bodyLineAngle = smoothSecondary(PoseGeometry.jointAngleDeg(shoulder, hip, ankle))
        val hipDeviation = PoseGeometry.signedVerticalDeviationFromLine(shoulder, hip, ankle)

        val targetBottom = when (currentExercise) {
            ExerciseType.DIAMOND_PUSH_UP -> 96f
            ExerciseType.PIKE_PUSH_UP -> 95f
            else -> 98f
        }
        val isPike = currentExercise == ExerciseType.PIKE_PUSH_UP
        val minLine = if (currentExercise == ExerciseType.DECLINE_PUSH_UP) 150f else 155f

        val bodyMisaligned = if (isPike) {
            bodyLineAngle > 152f
        } else {
            bodyLineAngle < minLine
        }
        var faultCue: String? = null
        val highlights = mutableMapOf(
            side.shoulderIdx to FeedbackSeverity.GOOD,
            side.elbowIdx to FeedbackSeverity.GOOD,
            side.hipIdx to FeedbackSeverity.GOOD
        )

        if (bodyMisaligned) {
            faultCue = if (isPike) {
                "Lift hips higher into an inverted V pike"
            } else if (hipDeviation > 0.03f) {
                "Keep core tight — lift sagging hips"
            } else {
                "Lower your hips to form a straight line"
            }
            highlights[side.hipIdx] = FeedbackSeverity.CORRECTION
        }

        val readyCue = when (currentExercise) {
            ExerciseType.DIAMOND_PUSH_UP -> "Hands close — tuck elbows and lower"
            ExerciseType.INCLINE_PUSH_UP -> "Brace core — lower chest to bench"
            ExerciseType.DECLINE_PUSH_UP -> "Keep shoulders stacked — lower slowly"
            ExerciseType.WIDE_GRIP_PUSH_UP -> "Hands wide — lower chest smoothly"
            ExerciseType.PIKE_PUSH_UP -> "Hips high in pike — lower head toward floor"
            else -> "Plank solid — lower chest toward floor"
        }

        val outcome = evaluateClosingRep(
            angle = elbowAngle,
            startDescentThreshold = 148f,
            targetPeakThreshold = targetBottom,
            returnThreshold = 158f,
            readyCue = readyCue,
            descendingCue = "Lower chest closer to target...",
            shallowCue = "Go lower — bend elbows past 90°",
            peakCue = "Good depth! Press back up",
            ascendingCue = "Push through palms!",
            cleanRepCue = "Full lockout! Rep ${repCount + 1}",
            faultRepCue = "Rep ${repCount + 1} — keep core tighter",
            faultActiveCue = faultCue,
            faultJoints = if (bodyMisaligned) listOf(side.hipIdx) else emptyList(),
            highlights = highlights,
            shallowJoint = side.elbowIdx,
            idleLabel = "Top Plank",
            activeLabel = "Lowering",
            peakLabel = "Bottom",
            returnLabel = "Pressing Up"
        )

        val score = computeScore(
            basePenalty = if (bodyLineAngle < 165f) ((165f - bodyLineAngle) * 1.4f).roundToInt() else 0,
            severity = outcome.severity
        )
        return buildState(elbowAngle, score, outcome)
    }

    // -------------------------------------------------------------------------
    // 2. Press & Tricep Extension Variants
    //    (DB Bench Press, Tricep Dip, Overhead Extension, Kickback,
    //     Skull Crusher, Shoulder Press, Arnold Press)
    // -------------------------------------------------------------------------
    private fun analyzePressLockout(landmarks: List<PosePoint>): FormAnalysisState {
        val side = pickSide(landmarks, useUpperOnly = true)
        if (!PoseGeometry.areVisible(landmarks, side.shoulderIdx, side.elbowIdx, side.wristIdx, side.hipIdx)) {
            return missingKeyJointsState("Show hips, shoulders, elbows, and wrists")
        }

        val shoulder = landmarks[side.shoulderIdx]
        val elbow = landmarks[side.elbowIdx]
        val wrist = landmarks[side.wristIdx]
        val hip = landmarks[side.hipIdx]

        val elbowAngle = smoothPrimary(PoseGeometry.jointAngleDeg(shoulder, elbow, wrist))
        val torsoTilt = smoothSecondary(PoseGeometry.verticalTiltDeg(shoulder, hip))
        val upperArmAngle = PoseGeometry.jointAngleDeg(hip, shoulder, elbow)
        val elbowVerticalTilt = PoseGeometry.verticalTiltDeg(elbow, shoulder)

        val highlights = mutableMapOf(
            side.shoulderIdx to FeedbackSeverity.GOOD,
            side.elbowIdx to FeedbackSeverity.GOOD,
            side.wristIdx to FeedbackSeverity.GOOD
        )

        var faultCue: String? = null
        val faultJoints = mutableListOf<Int>()

        when (currentExercise) {
            ExerciseType.SHOULDER_PRESS, ExerciseType.ARNOLD_PRESS, ExerciseType.DUMBBELL_PUSH_PRESS -> {
                if (torsoTilt > 24f) {
                    faultCue = "Brace core — avoid leaning back"
                    faultJoints += listOf(side.hipIdx, side.shoulderIdx)
                }
            }
            ExerciseType.OVERHEAD_TRICEP_EXTENSION, ExerciseType.SINGLE_ARM_OVERHEAD_EXTENSION -> {
                if (elbowVerticalTilt > 28f) {
                    faultCue = "Keep upper arm vertical — don't flare elbow"
                    faultJoints += listOf(side.elbowIdx, side.shoulderIdx)
                }
            }
            ExerciseType.TRICEP_KICKBACK -> {
                if (torsoTilt < 34f) {
                    faultCue = "Hinge forward more at the hips"
                    faultJoints += listOf(side.hipIdx, side.shoulderIdx)
                } else if (upperArmAngle > 34f) {
                    faultCue = "Pin elbow high to your torso"
                    faultJoints += listOf(side.elbowIdx)
                }
            }
            ExerciseType.CABLE_TRICEP_PUSHDOWN, ExerciseType.ROPE_TRICEP_PUSHDOWN -> {
                if (torsoTilt > 22f) {
                    faultCue = "Stand upright — don't lean into pushdown"
                    faultJoints += listOf(side.hipIdx, side.shoulderIdx)
                } else if (upperArmAngle > 32f) {
                    faultCue = "Pin elbows to ribs — extend forearms down"
                    faultJoints += listOf(side.elbowIdx)
                }
            }
            ExerciseType.TRICEP_DIP, ExerciseType.BENCH_DIP -> {
                if (torsoTilt > 32f) {
                    faultCue = "Keep torso upright — focus on triceps"
                    faultJoints += listOf(side.shoulderIdx)
                }
            }
            ExerciseType.CHEST_DIP -> {
                if (torsoTilt > 42f) {
                    faultCue = "Avoid excessive forward swing"
                    faultJoints += listOf(side.shoulderIdx, side.hipIdx)
                }
            }
            ExerciseType.DUMBBELL_BENCH_PRESS,
            ExerciseType.INCLINE_DUMBBELL_PRESS,
            ExerciseType.BARBELL_BENCH_PRESS,
            ExerciseType.CLOSE_GRIP_BENCH_PRESS -> {
                if (abs(wrist.x - elbow.x) > 0.14f && elbowAngle < 130f) {
                    faultCue = "Stack wrists directly over elbows"
                    faultJoints += listOf(side.wristIdx, side.elbowIdx)
                }
            }
            else -> Unit
        }

        val (startFlexThreshold, targetLockout, bottomReturn) = when (currentExercise) {
            ExerciseType.OVERHEAD_TRICEP_EXTENSION,
            ExerciseType.SINGLE_ARM_OVERHEAD_EXTENSION -> Triple(115f, 156f, 82f)
            ExerciseType.SKULL_CRUSHER -> Triple(115f, 158f, 85f)
            ExerciseType.TRICEP_KICKBACK -> Triple(122f, 155f, 95f)
            ExerciseType.CABLE_TRICEP_PUSHDOWN, ExerciseType.ROPE_TRICEP_PUSHDOWN -> Triple(118f, 158f, 90f)
            ExerciseType.TRICEP_DIP, ExerciseType.BENCH_DIP, ExerciseType.CHEST_DIP -> Triple(120f, 158f, 98f)
            ExerciseType.DUMBBELL_BENCH_PRESS,
            ExerciseType.INCLINE_DUMBBELL_PRESS,
            ExerciseType.BARBELL_BENCH_PRESS,
            ExerciseType.CLOSE_GRIP_BENCH_PRESS -> Triple(118f, 156f, 95f)
            else -> Triple(110f, 158f, 102f)
        }

        val requiresOverhead = currentExercise == ExerciseType.SHOULDER_PRESS ||
            currentExercise == ExerciseType.ARNOLD_PRESS ||
            currentExercise == ExerciseType.DUMBBELL_PUSH_PRESS
        val overheadSatisfied = !requiresOverhead || wrist.y < shoulder.y - 0.10f

        val outcome = evaluateOpeningRep(
            angle = elbowAngle,
            startOpeningThreshold = startFlexThreshold,
            targetLockoutThreshold = targetLockout,
            returnThreshold = bottomReturn,
            extraLockoutCondition = overheadSatisfied,
            readyCue = when (currentExercise) {
                ExerciseType.TRICEP_KICKBACK -> "Hinge torso, pin elbow, extend forearm back"
                ExerciseType.OVERHEAD_TRICEP_EXTENSION,
                ExerciseType.SINGLE_ARM_OVERHEAD_EXTENSION -> "Point elbows up — extend smoothly"
                ExerciseType.CABLE_TRICEP_PUSHDOWN,
                ExerciseType.ROPE_TRICEP_PUSHDOWN -> "Pin elbows at sides — lock out downward"
                ExerciseType.TRICEP_DIP, ExerciseType.BENCH_DIP, ExerciseType.CHEST_DIP ->
                    "Lower shoulders to 90° then press up"
                else -> "Start controlled — press to full lockout"
            },
            pressingCue = "Finish extending to full lockout...",
            shortLockoutCue = "Lock out arms completely at the top",
            lockoutCue = "Full lockout! Lower with control",
            loweringCue = "Control the negative back down",
            cleanRepCue = "Solid lockout! Rep ${repCount + 1}",
            faultRepCue = "Rep ${repCount + 1} — tighten form next rep",
            faultActiveCue = faultCue,
            faultJoints = faultJoints,
            highlights = highlights,
            shortJoint = side.elbowIdx,
            idleLabel = "Start Position",
            activeLabel = "Extending",
            peakLabel = "Lockout",
            returnLabel = "Lowering"
        )

        val penalty = when {
            faultCue != null -> 16
            else -> 0
        }
        return buildState(elbowAngle, computeScore(penalty, outcome.severity), outcome)
    }

    // -------------------------------------------------------------------------
    // 3. Curl & Row / Pull Flexion Variants
    //    (Bicep, Hammer, Concentration, Preacher, Chin-Up,
    //     Bent-Over Row, Single-Arm Row, Pull-Up, Lat Pulldown, Upright Row)
    // -------------------------------------------------------------------------
    private fun analyzeCurlOrRow(landmarks: List<PosePoint>): FormAnalysisState {
        val side = pickSide(landmarks, useUpperOnly = true)
        if (!PoseGeometry.areVisible(landmarks, side.shoulderIdx, side.elbowIdx, side.wristIdx, side.hipIdx)) {
            return missingKeyJointsState("Show shoulder, elbow, wrist, and hip")
        }

        val shoulder = landmarks[side.shoulderIdx]
        val elbow = landmarks[side.elbowIdx]
        val wrist = landmarks[side.wristIdx]
        val hip = landmarks[side.hipIdx]

        val elbowAngle = smoothPrimary(PoseGeometry.jointAngleDeg(shoulder, elbow, wrist))
        val upperArmSwing = smoothSecondary(PoseGeometry.jointAngleDeg(hip, shoulder, elbow))
        val torsoTilt = PoseGeometry.verticalTiltDeg(shoulder, hip)

        val highlights = mutableMapOf(
            side.shoulderIdx to FeedbackSeverity.GOOD,
            side.elbowIdx to FeedbackSeverity.GOOD,
            side.wristIdx to FeedbackSeverity.GOOD
        )

        var faultCue: String? = null
        val faultJoints = mutableListOf<Int>()

        when (currentExercise) {
            ExerciseType.BICEP_CURL,
            ExerciseType.HAMMER_CURL,
            ExerciseType.CONCENTRATION_CURL,
            ExerciseType.INCLINE_DUMBBELL_CURL,
            ExerciseType.BARBELL_CURL,
            ExerciseType.EZ_BAR_CURL,
            ExerciseType.CABLE_BICEP_CURL,
            ExerciseType.REVERSE_CURL -> {
                if (upperArmSwing > 32f) {
                    faultCue = "Pin elbows to sides — stop swinging"
                    faultJoints += listOf(side.shoulderIdx, side.elbowIdx)
                }
            }
            ExerciseType.PREACHER_CURL -> {
                if (torsoTilt > 28f) {
                    faultCue = "Keep chest braced — don't lean back"
                    faultJoints += listOf(side.shoulderIdx, side.hipIdx)
                }
            }
            ExerciseType.PENDLAY_ROW -> {
                if (torsoTilt < 48f) {
                    faultCue = "Hinge torso closer to parallel for Pendlay rows"
                    faultJoints += listOf(side.hipIdx, side.shoulderIdx)
                }
            }
            ExerciseType.BENT_OVER_ROW, ExerciseType.ONE_ARM_DUMBBELL_ROW, ExerciseType.T_BAR_ROW -> {
                if (torsoTilt < 32f) {
                    faultCue = "Hinge forward more — keep back flat"
                    faultJoints += listOf(side.hipIdx, side.shoulderIdx)
                }
            }
            ExerciseType.SEATED_CABLE_ROW, ExerciseType.LAT_PULLDOWN, ExerciseType.FACE_PULL -> {
                if (torsoTilt > 24f) {
                    faultCue = "Sit or stand tall — stop leaning far back"
                    faultJoints += listOf(side.hipIdx, side.shoulderIdx)
                }
            }
            ExerciseType.PULL_UP, ExerciseType.WIDE_GRIP_PULL_UP, ExerciseType.CHIN_UP -> {
                if (torsoTilt > 24f) {
                    faultCue = "Avoid swinging legs — pull strict"
                    faultJoints += listOf(side.hipIdx, side.shoulderIdx)
                }
            }
            ExerciseType.UPRIGHT_ROW -> {
                if (torsoTilt > 20f) {
                    faultCue = "Stand tall — avoid leaning back"
                    faultJoints += listOf(side.hipIdx, side.shoulderIdx)
                } else if (elbowAngle < 105f && elbow.y > wrist.y + 0.05f) {
                    faultCue = "Lead with elbows higher than wrists"
                    faultJoints += listOf(side.elbowIdx, side.wristIdx)
                }
            }
            else -> Unit
        }

        val (startThreshold, peakThreshold, returnThreshold) = when (currentExercise) {
            ExerciseType.BENT_OVER_ROW,
            ExerciseType.ONE_ARM_DUMBBELL_ROW,
            ExerciseType.PENDLAY_ROW,
            ExerciseType.T_BAR_ROW,
            ExerciseType.SEATED_CABLE_ROW,
            ExerciseType.FACE_PULL -> Triple(142f, 88f, 148f)
            ExerciseType.PULL_UP, ExerciseType.WIDE_GRIP_PULL_UP, ExerciseType.CHIN_UP -> Triple(145f, 75f, 152f)
            ExerciseType.LAT_PULLDOWN -> Triple(145f, 82f, 150f)
            ExerciseType.UPRIGHT_ROW -> Triple(145f, 88f, 150f)
            else -> Triple(140f, 55f, 150f) // Bicep curls
        }

        val isRowOrPull = currentExercise.muscleGroup == MuscleGroup.BACK ||
            currentExercise == ExerciseType.CHIN_UP ||
            currentExercise == ExerciseType.UPRIGHT_ROW

        val outcome = evaluateClosingRep(
            angle = elbowAngle,
            startDescentThreshold = startThreshold,
            targetPeakThreshold = peakThreshold,
            returnThreshold = returnThreshold,
            readyCue = when {
                currentExercise == ExerciseType.UPRIGHT_ROW -> "Lead with elbows up to shoulder height"
                isRowOrPull -> "Brace back — pull elbows back smoothly"
                else -> "Elbows pinned — curl smoothly"
            },
            descendingCue = if (isRowOrPull) "Pull all the way through..." else "Curl higher toward shoulder...",
            shallowCue = if (isRowOrPull) "Pull fuller range next rep" else "Curl all the way up next rep",
            peakCue = "Great squeeze! Lower with control",
            ascendingCue = "Slow eccentric back to full extension",
            cleanRepCue = "Clean rep! Rep ${repCount + 1}",
            faultRepCue = "Rep ${repCount + 1} — stabilize posture next rep",
            faultActiveCue = faultCue,
            faultJoints = faultJoints,
            highlights = highlights,
            shallowJoint = side.elbowIdx,
            idleLabel = "Extended",
            activeLabel = if (isRowOrPull) "Pulling" else "Curling",
            peakLabel = "Peak Squeeze",
            returnLabel = "Lowering"
        )

        val penalty = if (faultCue != null) 16 else 0
        return buildState(elbowAngle, computeScore(penalty, outcome.severity), outcome)
    }

    // -------------------------------------------------------------------------
    // 4. Arm Raise & Chest Fly Variants (Lateral Raise, Front Raise, DB Chest Fly)
    // -------------------------------------------------------------------------
    private fun analyzeArmRaiseOrFly(landmarks: List<PosePoint>): FormAnalysisState {
        val side = pickSide(landmarks, useUpperOnly = true)
        if (!PoseGeometry.areVisible(landmarks, side.shoulderIdx, side.elbowIdx, side.wristIdx, side.hipIdx)) {
            return missingKeyJointsState("Show hips, shoulders, elbows, and wrists")
        }

        val shoulder = landmarks[side.shoulderIdx]
        val elbow = landmarks[side.elbowIdx]
        val wrist = landmarks[side.wristIdx]
        val hip = landmarks[side.hipIdx]

        val armElevationAngle = smoothPrimary(PoseGeometry.jointAngleDeg(hip, shoulder, wrist))
        val elbowAngle = smoothSecondary(PoseGeometry.jointAngleDeg(shoulder, elbow, wrist))
        val torsoTilt = PoseGeometry.verticalTiltDeg(shoulder, hip)

        val highlights = mutableMapOf(
            side.shoulderIdx to FeedbackSeverity.GOOD,
            side.elbowIdx to FeedbackSeverity.GOOD,
            side.wristIdx to FeedbackSeverity.GOOD
        )

        var faultCue: String? = null
        val faultJoints = mutableListOf<Int>()

        val isChestFly = currentExercise == ExerciseType.DUMBBELL_CHEST_FLY ||
            currentExercise == ExerciseType.CABLE_CHEST_CROSSOVER
        val isRearDelt = currentExercise == ExerciseType.BENT_OVER_REAR_DELT_FLY

        if (elbowAngle < 122f) {
            faultCue = if (isChestFly) {
                "Keep a wide soft bend — don't turn fly into a press"
            } else {
                "Keep arms straighter with a soft elbow bend"
            }
            faultJoints += side.elbowIdx
        } else if (isRearDelt && torsoTilt < 36f) {
            faultCue = "Hinge forward at hips to target rear delts"
            faultJoints += listOf(side.hipIdx, side.shoulderIdx)
        } else if (!isChestFly && !isRearDelt && currentExercise != ExerciseType.REVERSE_PEC_DECK && torsoTilt > 22f) {
            faultCue = "Stand tall — avoid swinging torso"
            faultJoints += listOf(side.hipIdx, side.shoulderIdx)
        } else if (!isChestFly && armElevationAngle > 112f) {
            faultCue = "Stop at shoulder height — avoid shrugging"
            faultJoints += side.shoulderIdx
        }

        val outcome = evaluateOpeningRep(
            angle = armElevationAngle,
            startOpeningThreshold = 34f,
            targetLockoutThreshold = 78f,
            returnThreshold = 26f,
            extraLockoutCondition = true,
            readyCue = when (currentExercise) {
                ExerciseType.DUMBBELL_CHEST_FLY, ExerciseType.CABLE_CHEST_CROSSOVER ->
                    "Open wide with soft elbows, squeeze chest together"
                ExerciseType.LATERAL_RAISE, ExerciseType.CABLE_LATERAL_RAISE ->
                    "Lead with elbows out to shoulder height"
                ExerciseType.BENT_OVER_REAR_DELT_FLY, ExerciseType.REVERSE_PEC_DECK ->
                    "Sweep arms wide with soft elbows, squeeze shoulder blades"
                else -> "Raise smoothly forward to shoulder level"
            },
            pressingCue = "Raise up to shoulder height...",
            shortLockoutCue = "Raise all the way to shoulder level",
            lockoutCue = "Great height! Lower slowly",
            loweringCue = "Control arms down without dropping",
            cleanRepCue = "Smooth control! Rep ${repCount + 1}",
            faultRepCue = "Rep ${repCount + 1} — keep elbows soft & steady",
            faultActiveCue = faultCue,
            faultJoints = faultJoints,
            highlights = highlights,
            shortJoint = side.wristIdx,
            idleLabel = "Arms Down",
            activeLabel = "Raising",
            peakLabel = "Shoulder Level",
            returnLabel = "Lowering"
        )

        val penalty = if (faultCue != null) 15 else 0
        return buildState(armElevationAngle, computeScore(penalty, outcome.severity), outcome)
    }

    // -------------------------------------------------------------------------
    // 5. Squat & Lunge Variants (Squat, Goblet Squat, Forward Lunge)
    // -------------------------------------------------------------------------
    private fun analyzeSquatOrLunge(landmarks: List<PosePoint>): FormAnalysisState {
        val side = pickSide(landmarks, useUpperOnly = false)
        if (!PoseGeometry.areVisible(landmarks, side.shoulderIdx, side.hipIdx, side.kneeIdx, side.ankleIdx)) {
            return missingKeyJointsState("Show shoulders, hips, knees, and ankles")
        }

        val shoulder = landmarks[side.shoulderIdx]
        val hip = landmarks[side.hipIdx]
        val knee = landmarks[side.kneeIdx]
        val ankle = landmarks[side.ankleIdx]

        val kneeAngle = smoothPrimary(PoseGeometry.jointAngleDeg(hip, knee, ankle))
        val torsoTilt = smoothSecondary(PoseGeometry.verticalTiltDeg(shoulder, hip))

        val isSingleLegLunge = currentExercise == ExerciseType.LUNGE ||
            currentExercise == ExerciseType.REVERSE_LUNGE ||
            currentExercise == ExerciseType.BULGARIAN_SPLIT_SQUAT ||
            currentExercise == ExerciseType.STEP_UP

        val maxLean = when (currentExercise) {
            ExerciseType.LUNGE, ExerciseType.REVERSE_LUNGE, ExerciseType.STEP_UP -> 26f
            ExerciseType.BULGARIAN_SPLIT_SQUAT -> 30f
            ExerciseType.GOBLET_SQUAT, ExerciseType.SUMO_SQUAT -> 38f
            else -> 45f
        }
        val targetDepth = when (currentExercise) {
            ExerciseType.GOBLET_SQUAT -> 98f
            ExerciseType.SUMO_SQUAT -> 102f
            else -> 104f
        }

        val highlights = mutableMapOf(
            side.hipIdx to FeedbackSeverity.GOOD,
            side.kneeIdx to FeedbackSeverity.GOOD,
            side.ankleIdx to FeedbackSeverity.GOOD
        )

        val leaningTooFar = torsoTilt > maxLean && kneeAngle < 155f
        val faultCue = if (leaningTooFar) {
            if (isSingleLegLunge) {
                "Keep torso upright — don't lean over front knee"
            } else {
                "Keep chest up — reduce forward lean"
            }
        } else {
            null
        }

        val outcome = evaluateClosingRep(
            angle = kneeAngle,
            startDescentThreshold = 152f,
            targetPeakThreshold = targetDepth,
            returnThreshold = 158f,
            readyCue = when (currentExercise) {
                ExerciseType.LUNGE, ExerciseType.REVERSE_LUNGE -> "Step and drop back knee straight down"
                ExerciseType.BULGARIAN_SPLIT_SQUAT -> "Drop hips straight down — front shin steady"
                ExerciseType.STEP_UP -> "Drive through front heel to stand tall"
                else -> "Ready — brace core and squat down"
            },
            descendingCue = "Go deeper — aim thighs parallel",
            shallowCue = "Too shallow — lower hips next rep",
            peakCue = "Great depth! Drive up through heels",
            ascendingCue = "Drive up strong!",
            cleanRepCue = "Clean depth! Rep ${repCount + 1}",
            faultRepCue = "Rep ${repCount + 1} — keep chest taller next rep",
            faultActiveCue = faultCue,
            faultJoints = if (leaningTooFar) listOf(side.shoulderIdx, side.hipIdx) else emptyList(),
            highlights = highlights,
            shallowJoint = side.kneeIdx,
            idleLabel = "Standing",
            activeLabel = "Descending",
            peakLabel = "Target Depth",
            returnLabel = "Ascending"
        )

        val penalty = if (torsoTilt > maxLean) ((torsoTilt - maxLean) * 1.5f).roundToInt() else 0
        return buildState(kneeAngle, computeScore(penalty, outcome.severity), outcome)
    }

    // -------------------------------------------------------------------------
    // 6. Hip Hinge (Romanian Deadlift)
    // -------------------------------------------------------------------------
    private fun analyzeHipHinge(landmarks: List<PosePoint>): FormAnalysisState {
        val side = pickSide(landmarks, useUpperOnly = false)
        if (!PoseGeometry.areVisible(landmarks, side.shoulderIdx, side.hipIdx, side.kneeIdx, side.ankleIdx)) {
            return missingKeyJointsState("Show shoulders, hips, knees, and ankles")
        }

        val shoulder = landmarks[side.shoulderIdx]
        val hip = landmarks[side.hipIdx]
        val knee = landmarks[side.kneeIdx]
        val ankle = landmarks[side.ankleIdx]

        val hipAngle = smoothPrimary(PoseGeometry.jointAngleDeg(shoulder, hip, knee))
        val kneeAngle = smoothSecondary(PoseGeometry.jointAngleDeg(hip, knee, ankle))

        val highlights = mutableMapOf(
            side.shoulderIdx to FeedbackSeverity.GOOD,
            side.hipIdx to FeedbackSeverity.GOOD,
            side.kneeIdx to FeedbackSeverity.GOOD
        )

        val squattingInsteadOfHinging = kneeAngle < 140f && hipAngle < 155f
        val faultCue = if (squattingInsteadOfHinging) {
            "Push hips back — keep knees softly bent, don't squat"
        } else {
            null
        }

        val outcome = evaluateClosingRep(
            angle = hipAngle,
            startDescentThreshold = 158f,
            targetPeakThreshold = 108f,
            returnThreshold = 162f,
            readyCue = "Soft knees — hinge hips straight back",
            descendingCue = "Push hips back along your thighs...",
            shallowCue = "Hinge deeper to feel hamstring stretch",
            peakCue = "Good hinge! Drive hips forward to stand",
            ascendingCue = "Squeeze glutes to lock out",
            cleanRepCue = "Clean RDL hinge! Rep ${repCount + 1}",
            faultRepCue = "Rep ${repCount + 1} — bend knees less next rep",
            faultActiveCue = faultCue,
            faultJoints = if (squattingInsteadOfHinging) listOf(side.kneeIdx) else emptyList(),
            highlights = highlights,
            shallowJoint = side.hipIdx,
            idleLabel = "Standing",
            activeLabel = "Hinging",
            peakLabel = "Bottom Hinge",
            returnLabel = "Locking Out"
        )

        val penalty = if (kneeAngle < 140f) ((140f - kneeAngle) * 1.4f).roundToInt() else 0
        return buildState(hipAngle, computeScore(penalty, outcome.severity), outcome)
    }

    // -------------------------------------------------------------------------
    // 7. Isometric Holds (Wall Sit, Superman Hold)
    // -------------------------------------------------------------------------
    private fun analyzeIsometricHold(landmarks: List<PosePoint>, timestampMs: Long): FormAnalysisState {
        return when (currentExercise) {
            ExerciseType.WALL_SIT -> analyzeWallSit(landmarks, timestampMs)
            else -> analyzeSupermanHold(landmarks, timestampMs)
        }
    }

    private fun analyzeWallSit(landmarks: List<PosePoint>, timestampMs: Long): FormAnalysisState {
        val side = pickSide(landmarks, useUpperOnly = false)
        if (!PoseGeometry.areVisible(landmarks, side.shoulderIdx, side.hipIdx, side.kneeIdx, side.ankleIdx)) {
            lastHoldTimestampMs = null
            return missingKeyJointsState("Show shoulders, hips, knees, and ankles")
        }

        val shoulder = landmarks[side.shoulderIdx]
        val hip = landmarks[side.hipIdx]
        val knee = landmarks[side.kneeIdx]
        val ankle = landmarks[side.ankleIdx]

        val kneeAngle = smoothPrimary(PoseGeometry.jointAngleDeg(hip, knee, ankle))
        val torsoTilt = smoothSecondary(PoseGeometry.verticalTiltDeg(shoulder, hip))

        val highlights = mutableMapOf(
            side.shoulderIdx to FeedbackSeverity.GOOD,
            side.hipIdx to FeedbackSeverity.GOOD,
            side.kneeIdx to FeedbackSeverity.GOOD
        )

        val severity: FeedbackSeverity
        val message: String
        val phaseLabel: String

        if (torsoTilt > 20f) {
            lastHoldTimestampMs = null
            severity = FeedbackSeverity.CORRECTION
            phaseLabel = "Back Upright"
            message = "Press back flat against wall — stay upright"
            highlights[side.shoulderIdx] = FeedbackSeverity.CORRECTION
            highlights[side.hipIdx] = FeedbackSeverity.CORRECTION
        } else if (kneeAngle > 116f) {
            lastHoldTimestampMs = null
            severity = FeedbackSeverity.WARNING
            phaseLabel = "Sink Lower"
            message = "Slide hips down until knees reach 90°"
            highlights[side.kneeIdx] = FeedbackSeverity.WARNING
        } else if (kneeAngle < 72f) {
            lastHoldTimestampMs = null
            severity = FeedbackSeverity.WARNING
            phaseLabel = "Too Low"
            message = "Raise slightly so knees stay at 90°"
            highlights[side.kneeIdx] = FeedbackSeverity.WARNING
        } else {
            accumulateHold(timestampMs)
            severity = FeedbackSeverity.GOOD
            phaseLabel = "Holding 90°"
            message = "Strong 90° wall sit — keep breathing!"
        }

        val penalty = if (torsoTilt > 15f) ((torsoTilt - 15f) * 1.6f).roundToInt() else 0
        return FormAnalysisState(
            exercise = ExerciseType.WALL_SIT,
            holdSeconds = (holdAccumulatedMs / 1000L).toInt(),
            phaseLabel = phaseLabel,
            primaryAngleDeg = kneeAngle,
            formScore = computeScore(penalty, severity),
            feedbackSeverity = severity,
            feedbackMessage = message,
            jointHighlights = highlights,
            bodyVisible = true
        )
    }

    private fun analyzeSupermanHold(landmarks: List<PosePoint>, timestampMs: Long): FormAnalysisState {
        val side = pickSide(landmarks, useUpperOnly = false)
        if (!PoseGeometry.areVisible(landmarks, side.shoulderIdx, side.hipIdx, side.ankleIdx)) {
            lastHoldTimestampMs = null
            return missingKeyJointsState("Lie sideways to camera: shoulders, hips, and ankles")
        }

        val shoulder = landmarks[side.shoulderIdx]
        val hip = landmarks[side.hipIdx]
        val ankle = landmarks[side.ankleIdx]

        val bodyArchAngle = smoothPrimary(PoseGeometry.jointAngleDeg(shoulder, hip, ankle))
        val isHorizontal = abs(shoulder.x - ankle.x) > abs(shoulder.y - ankle.y) * 0.85f
        val chestLifted = shoulder.y < hip.y - 0.025f

        val highlights = mutableMapOf(
            side.shoulderIdx to FeedbackSeverity.GOOD,
            side.hipIdx to FeedbackSeverity.GOOD,
            side.ankleIdx to FeedbackSeverity.GOOD
        )

        val severity: FeedbackSeverity
        val message: String
        val phaseLabel: String

        if (!isHorizontal) {
            lastHoldTimestampMs = null
            severity = FeedbackSeverity.INFO
            phaseLabel = "Lie Prone"
            message = "Lie face down horizontal to the camera"
        } else if (!chestLifted || bodyArchAngle > 170f) {
            lastHoldTimestampMs = null
            severity = FeedbackSeverity.CORRECTION
            phaseLabel = "Lift Higher"
            message = "Lift chest and legs off the floor together"
            highlights[side.shoulderIdx] = FeedbackSeverity.CORRECTION
            highlights[side.ankleIdx] = FeedbackSeverity.CORRECTION
        } else {
            accumulateHold(timestampMs)
            severity = FeedbackSeverity.GOOD
            phaseLabel = "Holding Arch"
            message = "Great back extension — squeeze glutes and hold!"
        }

        return FormAnalysisState(
            exercise = ExerciseType.SUPERMAN_HOLD,
            holdSeconds = (holdAccumulatedMs / 1000L).toInt(),
            phaseLabel = phaseLabel,
            primaryAngleDeg = bodyArchAngle,
            formScore = computeScore(0, severity),
            feedbackSeverity = severity,
            feedbackMessage = message,
            jointHighlights = highlights,
            bodyVisible = true
        )
    }

    private fun accumulateHold(timestampMs: Long) {
        val prev = lastHoldTimestampMs
        if (prev != null && timestampMs > prev) {
            holdAccumulatedMs += (timestampMs - prev).coerceAtMost(500L)
        }
        lastHoldTimestampMs = timestampMs
    }

    // -------------------------------------------------------------------------
    // Shared Rep State Machine Helpers
    // -------------------------------------------------------------------------
    private data class RepOutcome(
        val phaseLabel: String,
        val severity: FeedbackSeverity,
        val message: String,
        val highlights: Map<Int, FeedbackSeverity>
    )

    /**
     * Evaluates exercises whose target peak is a smaller joint angle (e.g. Squat, Push-Up, Curl, Row, RDL).
     */
    private fun evaluateClosingRep(
        angle: Float,
        startDescentThreshold: Float,
        targetPeakThreshold: Float,
        returnThreshold: Float,
        readyCue: String,
        descendingCue: String,
        shallowCue: String,
        peakCue: String,
        ascendingCue: String,
        cleanRepCue: String,
        faultRepCue: String,
        faultActiveCue: String?,
        faultJoints: List<Int>,
        highlights: MutableMap<Int, FeedbackSeverity>,
        shallowJoint: Int,
        idleLabel: String,
        activeLabel: String,
        peakLabel: String,
        returnLabel: String
    ): RepOutcome {
        var severity = FeedbackSeverity.GOOD
        var message = readyCue
        var phaseLabel = idleLabel

        if (faultActiveCue != null && repPhase != RepPhase.IDLE) {
            hadFormFaultInRep = true
            severity = FeedbackSeverity.CORRECTION
            message = faultActiveCue
            faultJoints.forEach { highlights[it] = FeedbackSeverity.CORRECTION }
        }

        when (repPhase) {
            RepPhase.IDLE -> {
                if (angle < startDescentThreshold) {
                    repPhase = RepPhase.ACTIVE
                    hadFormFaultInRep = faultActiveCue != null
                    phaseLabel = activeLabel
                    if (faultActiveCue != null) {
                        severity = FeedbackSeverity.CORRECTION
                        message = faultActiveCue
                        faultJoints.forEach { highlights[it] = FeedbackSeverity.CORRECTION }
                    } else {
                        severity = FeedbackSeverity.INFO
                        message = descendingCue
                    }
                } else if (lastFeedbackMessage.isNotEmpty()) {
                    message = lastFeedbackMessage
                    severity = lastSeverity
                }
            }

            RepPhase.ACTIVE -> {
                phaseLabel = activeLabel
                if (angle <= targetPeakThreshold) {
                    repPhase = RepPhase.PEAK_REACHED
                    phaseLabel = peakLabel
                    if (faultActiveCue == null) {
                        severity = FeedbackSeverity.GOOD
                        message = peakCue
                    }
                } else if (angle >= returnThreshold) {
                    repPhase = RepPhase.IDLE
                    severity = FeedbackSeverity.WARNING
                    message = shallowCue
                    highlights[shallowJoint] = FeedbackSeverity.WARNING
                    lastFeedbackMessage = message
                    lastSeverity = severity
                } else if (faultActiveCue == null) {
                    severity = FeedbackSeverity.INFO
                    message = descendingCue
                }
            }

            RepPhase.PEAK_REACHED -> {
                phaseLabel = if (angle <= targetPeakThreshold + 6f) peakLabel else returnLabel
                if (angle >= returnThreshold) {
                    repPhase = RepPhase.IDLE
                    phaseLabel = idleLabel
                    if (hadFormFaultInRep) {
                        severity = FeedbackSeverity.WARNING
                        message = faultRepCue
                    } else {
                        severity = FeedbackSeverity.GOOD
                        message = cleanRepCue
                    }
                    repCount++
                    if (!hadFormFaultInRep) cleanRepCount++
                    lastFeedbackMessage = message
                    lastSeverity = severity
                } else if (faultActiveCue == null) {
                    severity = FeedbackSeverity.GOOD
                    message = ascendingCue
                }
            }
        }

        return RepOutcome(phaseLabel, severity, message, highlights)
    }

    /**
     * Evaluates exercises whose target peak is a larger joint angle (e.g. Press, Extension, Raise, Fly).
     */
    private fun evaluateOpeningRep(
        angle: Float,
        startOpeningThreshold: Float,
        targetLockoutThreshold: Float,
        returnThreshold: Float,
        extraLockoutCondition: Boolean,
        readyCue: String,
        pressingCue: String,
        shortLockoutCue: String,
        lockoutCue: String,
        loweringCue: String,
        cleanRepCue: String,
        faultRepCue: String,
        faultActiveCue: String?,
        faultJoints: List<Int>,
        highlights: MutableMap<Int, FeedbackSeverity>,
        shortJoint: Int,
        idleLabel: String,
        activeLabel: String,
        peakLabel: String,
        returnLabel: String
    ): RepOutcome {
        var severity = FeedbackSeverity.GOOD
        var message = readyCue
        var phaseLabel = idleLabel

        if (faultActiveCue != null && repPhase != RepPhase.IDLE) {
            hadFormFaultInRep = true
            severity = FeedbackSeverity.CORRECTION
            message = faultActiveCue
            faultJoints.forEach { highlights[it] = FeedbackSeverity.CORRECTION }
        }

        when (repPhase) {
            RepPhase.IDLE -> {
                if (angle > startOpeningThreshold && angle < targetLockoutThreshold + 5f) {
                    repPhase = RepPhase.ACTIVE
                    hadFormFaultInRep = faultActiveCue != null
                    phaseLabel = activeLabel
                    if (faultActiveCue != null) {
                        severity = FeedbackSeverity.CORRECTION
                        message = faultActiveCue
                        faultJoints.forEach { highlights[it] = FeedbackSeverity.CORRECTION }
                    } else {
                        severity = FeedbackSeverity.INFO
                        message = pressingCue
                    }
                } else if (lastFeedbackMessage.isNotEmpty()) {
                    message = lastFeedbackMessage
                    severity = lastSeverity
                }
            }

            RepPhase.ACTIVE -> {
                phaseLabel = activeLabel
                if (angle >= targetLockoutThreshold && extraLockoutCondition) {
                    repPhase = RepPhase.PEAK_REACHED
                    phaseLabel = peakLabel
                    if (faultActiveCue == null) {
                        severity = FeedbackSeverity.GOOD
                        message = lockoutCue
                    }
                } else if (angle <= returnThreshold) {
                    repPhase = RepPhase.IDLE
                    severity = FeedbackSeverity.WARNING
                    message = shortLockoutCue
                    highlights[shortJoint] = FeedbackSeverity.WARNING
                    lastFeedbackMessage = message
                    lastSeverity = severity
                } else if (faultActiveCue == null) {
                    severity = FeedbackSeverity.INFO
                    message = pressingCue
                }
            }

            RepPhase.PEAK_REACHED -> {
                phaseLabel = returnLabel
                if (angle <= returnThreshold) {
                    repPhase = RepPhase.IDLE
                    phaseLabel = idleLabel
                    if (hadFormFaultInRep) {
                        severity = FeedbackSeverity.WARNING
                        message = faultRepCue
                    } else {
                        severity = FeedbackSeverity.GOOD
                        message = cleanRepCue
                    }
                    repCount++
                    if (!hadFormFaultInRep) cleanRepCount++
                    lastFeedbackMessage = message
                    lastSeverity = severity
                } else if (faultActiveCue == null) {
                    severity = FeedbackSeverity.GOOD
                    message = loweringCue
                }
            }
        }

        return RepOutcome(phaseLabel, severity, message, highlights)
    }

    private fun buildState(primaryAngle: Float, score: Int, outcome: RepOutcome): FormAnalysisState {
        return FormAnalysisState(
            exercise = currentExercise,
            repCount = repCount,
            cleanRepCount = cleanRepCount,
            holdSeconds = (holdAccumulatedMs / 1000L).toInt(),
            phaseLabel = outcome.phaseLabel,
            primaryAngleDeg = primaryAngle,
            formScore = score,
            feedbackSeverity = outcome.severity,
            feedbackMessage = outcome.message,
            jointHighlights = outcome.highlights,
            bodyVisible = true
        )
    }

    private fun missingKeyJointsState(message: String): FormAnalysisState {
        lastHoldTimestampMs = null
        return FormAnalysisState(
            exercise = currentExercise,
            repCount = repCount,
            cleanRepCount = cleanRepCount,
            holdSeconds = (holdAccumulatedMs / 1000L).toInt(),
            phaseLabel = "Adjust Camera",
            primaryAngleDeg = smoothedPrimaryAngle,
            formScore = 100,
            feedbackSeverity = FeedbackSeverity.INFO,
            feedbackMessage = message,
            bodyVisible = false
        )
    }

    private fun smoothPrimary(raw: Float): Float {
        val next = smoothedPrimaryAngle?.let { prev -> prev + emaAlpha() * (raw - prev) } ?: raw
        smoothedPrimaryAngle = next
        return next
    }

    private fun smoothSecondary(raw: Float): Float {
        val next = smoothedSecondaryAngle?.let { prev -> prev + emaAlpha() * (raw - prev) } ?: raw
        smoothedSecondaryAngle = next
        return next
    }

    /** Time-constant based EMA weight so smoothing behaves the same at 15, 30 or 60 FPS. */
    private fun emaAlpha(): Float = 1f - exp(-frameDtMs / SMOOTHING_TAU_MS)

    private fun updateFrameTiming(timestampMs: Long) {
        val prev = lastFrameTimestampMs
        frameDtMs = if (prev != null && timestampMs > prev) {
            (timestampMs - prev).toFloat().coerceIn(MIN_FRAME_DT_MS, MAX_FRAME_DT_MS)
        } else {
            DEFAULT_FRAME_DT_MS
        }
        lastFrameTimestampMs = timestampMs
    }

    /**
     * If the person leaves the frame mid-rep for long enough, abandon that rep. Otherwise a stale
     * ACTIVE/PEAK phase could finish later as a phantom rep when they step back in.
     */
    private fun noteTracking(bodyVisible: Boolean, timestampMs: Long) {
        if (bodyVisible) {
            lastTrackedTimestampMs = timestampMs
            return
        }
        val lastSeen = lastTrackedTimestampMs ?: return
        if (timestampMs - lastSeen > LOST_TRACKING_RESET_MS) {
            repPhase = RepPhase.IDLE
            hadFormFaultInRep = false
            smoothedPrimaryAngle = null
            smoothedSecondaryAngle = null
            lockedSide = null
            lastTrackedTimestampMs = null
        }
    }

    /**
     * Picks the better-visible body side but sticks with the current side unless the other one is
     * clearly better. Switching sides invalidates the smoothed angles, so they are reset.
     */
    private fun pickSide(landmarks: List<PosePoint>, useUpperOnly: Boolean): SideLandmarks {
        val side = PoseGeometry.pickVisibleSide(landmarks, useUpperOnly, preferred = lockedSide)
        if (lockedSide != null && lockedSide != side.side) {
            smoothedPrimaryAngle = null
            smoothedSecondaryAngle = null
        }
        lockedSide = side.side
        return side
    }

    private fun computeScore(basePenalty: Int, severity: FeedbackSeverity): Int {
        val severityPenalty = when (severity) {
            FeedbackSeverity.GOOD, FeedbackSeverity.INFO -> 0
            FeedbackSeverity.WARNING -> 10
            FeedbackSeverity.CORRECTION -> 20
        }
        return (100 - basePenalty - severityPenalty).coerceIn(35, 100)
    }

    companion object {
        /** ~0.42 EMA weight at a 50 ms frame interval, the value the original tuning used. */
        private const val SMOOTHING_TAU_MS = 92f
        private const val DEFAULT_FRAME_DT_MS = 50f
        private const val MIN_FRAME_DT_MS = 1f
        private const val MAX_FRAME_DT_MS = 250f
        private const val LOST_TRACKING_RESET_MS = 1500L
    }
}
