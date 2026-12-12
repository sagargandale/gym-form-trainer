package com.gymform.trainer.biomechanics

enum class MuscleGroup(
    val displayName: String,
    val tagline: String
) {
    CHEST("Chest", "Pecs & pressing strength"),
    TRICEPS("Triceps", "Arm lockout & elbow extension"),
    BACK("Back", "Lats, upper back & posture"),
    BICEPS("Biceps", "Elbow flexion & peak contraction"),
    SHOULDER("Shoulder", "Delts & overhead stability"),
    LEGS("Legs", "Quads, glutes & hamstrings")
}

enum class MovementPattern {
    PUSH_UP_LINE,
    PRESS_LOCKOUT,
    ARM_RAISE_FLY,
    CURL_OR_ROW_FLEXION,
    SQUAT_OR_LUNGE,
    HIP_HINGE,
    ISOMETRIC_HOLD
}

enum class ExerciseType(
    val muscleGroup: MuscleGroup,
    val displayName: String,
    val setupTip: String,
    val primaryMetricLabel: String,
    val pattern: MovementPattern,
    val isHoldExercise: Boolean = false
) {
    // =========================================================================
    // 1. CHEST (10)
    // =========================================================================
    PUSH_UP(
        muscleGroup = MuscleGroup.CHEST,
        displayName = "Push-Up",
        setupTip = "Place phone on the floor to your side showing shoulders to ankles.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PUSH_UP_LINE
    ),
    INCLINE_PUSH_UP(
        muscleGroup = MuscleGroup.CHEST,
        displayName = "Incline Push-Up",
        setupTip = "Place hands on a bench/box and position phone to your side.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PUSH_UP_LINE
    ),
    DECLINE_PUSH_UP(
        muscleGroup = MuscleGroup.CHEST,
        displayName = "Decline Push-Up",
        setupTip = "Elevate feet on a bench and show full body from the side.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PUSH_UP_LINE
    ),
    WIDE_GRIP_PUSH_UP(
        muscleGroup = MuscleGroup.CHEST,
        displayName = "Wide Push-Up",
        setupTip = "Set hands wider than shoulders; keep camera to your side.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PUSH_UP_LINE
    ),
    DUMBBELL_BENCH_PRESS(
        muscleGroup = MuscleGroup.CHEST,
        displayName = "DB Bench Press",
        setupTip = "Place phone to your side at bench height so elbow and wrist travel are clear.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    INCLINE_DUMBBELL_PRESS(
        muscleGroup = MuscleGroup.CHEST,
        displayName = "Incline DB Press",
        setupTip = "Set bench to 30–45° incline with camera to your side.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    BARBELL_BENCH_PRESS(
        muscleGroup = MuscleGroup.CHEST,
        displayName = "Barbell Bench Press",
        setupTip = "Position phone sideways at bench height showing full arm lockout.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    CHEST_DIP(
        muscleGroup = MuscleGroup.CHEST,
        displayName = "Chest Dip",
        setupTip = "Lean slightly forward on parallel bars with camera to your side.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    DUMBBELL_CHEST_FLY(
        muscleGroup = MuscleGroup.CHEST,
        displayName = "DB Chest Fly",
        setupTip = "Angle camera to track wide arm sweep with a soft elbow bend.",
        primaryMetricLabel = "Arm Sweep",
        pattern = MovementPattern.ARM_RAISE_FLY
    ),
    CABLE_CHEST_CROSSOVER(
        muscleGroup = MuscleGroup.CHEST,
        displayName = "Cable Crossover",
        setupTip = "Stand centered facing camera 6 ft back so both arms stay in frame.",
        primaryMetricLabel = "Arm Sweep",
        pattern = MovementPattern.ARM_RAISE_FLY
    ),

    // =========================================================================
    // 2. TRICEPS (10)
    // =========================================================================
    TRICEP_DIP(
        muscleGroup = MuscleGroup.TRICEPS,
        displayName = "Tricep Dip",
        setupTip = "Place phone to your side showing shoulders, elbows, and hips.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    BENCH_DIP(
        muscleGroup = MuscleGroup.TRICEPS,
        displayName = "Bench Dip",
        setupTip = "Set camera sideways at bench height showing torso and elbow depth.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    OVERHEAD_TRICEP_EXTENSION(
        muscleGroup = MuscleGroup.TRICEPS,
        displayName = "Overhead Extension",
        setupTip = "Stand sideways 5–6 ft away so raised elbows stay inside frame.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    SINGLE_ARM_OVERHEAD_EXTENSION(
        muscleGroup = MuscleGroup.TRICEPS,
        displayName = "1-Arm Overhead Ext",
        setupTip = "Face sideways with working arm toward camera; keep upper arm vertical.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    TRICEP_KICKBACK(
        muscleGroup = MuscleGroup.TRICEPS,
        displayName = "Tricep Kickback",
        setupTip = "Hinge forward sideways to camera showing hip, shoulder, elbow, and wrist.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    CABLE_TRICEP_PUSHDOWN(
        muscleGroup = MuscleGroup.TRICEPS,
        displayName = "Cable Pushdown",
        setupTip = "Stand sideways to the cable stack with elbows pinned at your ribs.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    ROPE_TRICEP_PUSHDOWN(
        muscleGroup = MuscleGroup.TRICEPS,
        displayName = "Rope Pushdown",
        setupTip = "Stand sideways 5 ft away; press handles down without swinging shoulders.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    DIAMOND_PUSH_UP(
        muscleGroup = MuscleGroup.TRICEPS,
        displayName = "Diamond Push-Up",
        setupTip = "Set phone low to your side showing shoulders, hips, and ankles.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PUSH_UP_LINE
    ),
    CLOSE_GRIP_BENCH_PRESS(
        muscleGroup = MuscleGroup.TRICEPS,
        displayName = "Close-Grip Bench",
        setupTip = "Position phone sideways at bench height showing elbows tucked near ribs.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    SKULL_CRUSHER(
        muscleGroup = MuscleGroup.TRICEPS,
        displayName = "Skull Crusher",
        setupTip = "Lie on bench with camera to your side tracking upper-arm stability.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),

    // =========================================================================
    // 3. BACK (10)
    // =========================================================================
    BENT_OVER_ROW(
        muscleGroup = MuscleGroup.BACK,
        displayName = "Bent-Over Row",
        setupTip = "Stand sideways 6 ft away showing knees, hips, shoulders, and elbows.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    ONE_ARM_DUMBBELL_ROW(
        muscleGroup = MuscleGroup.BACK,
        displayName = "Single-Arm Row",
        setupTip = "Face sideways with working arm toward camera so torso hinge is visible.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    PENDLAY_ROW(
        muscleGroup = MuscleGroup.BACK,
        displayName = "Pendlay Row",
        setupTip = "Hinge torso nearly parallel to the floor sideways to the camera.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    T_BAR_ROW(
        muscleGroup = MuscleGroup.BACK,
        displayName = "T-Bar Row",
        setupTip = "Stand sideways 6 ft away showing flat back hinge and full elbow pull.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    SEATED_CABLE_ROW(
        muscleGroup = MuscleGroup.BACK,
        displayName = "Seated Cable Row",
        setupTip = "Place camera sideways to the row bench; keep torso tall and steady.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    PULL_UP(
        muscleGroup = MuscleGroup.BACK,
        displayName = "Pull-Up",
        setupTip = "Frame full bar height down to your hips so full hang and top pull are visible.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    WIDE_GRIP_PULL_UP(
        muscleGroup = MuscleGroup.BACK,
        displayName = "Wide Pull-Up",
        setupTip = "Frame bar down to hips; avoid kipping or swinging your legs.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    LAT_PULLDOWN(
        muscleGroup = MuscleGroup.BACK,
        displayName = "Lat Pulldown",
        setupTip = "Place phone at a 45° side angle showing hips, torso, and elbows.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    FACE_PULL(
        muscleGroup = MuscleGroup.BACK,
        displayName = "Face Pull",
        setupTip = "Stand sideways 5–6 ft away; pull rope toward forehead with high elbows.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    SUPERMAN_HOLD(
        muscleGroup = MuscleGroup.BACK,
        displayName = "Superman Hold",
        setupTip = "Lie face down sideways to camera showing shoulders, hips, and ankles.",
        primaryMetricLabel = "Back Arch",
        pattern = MovementPattern.ISOMETRIC_HOLD,
        isHoldExercise = true
    ),

    // =========================================================================
    // 4. BICEPS (10)
    // =========================================================================
    BICEP_CURL(
        muscleGroup = MuscleGroup.BICEPS,
        displayName = "Bicep Curl",
        setupTip = "Stand 5–6 ft away slightly sideways so elbow and hip stay in frame.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    HAMMER_CURL(
        muscleGroup = MuscleGroup.BICEPS,
        displayName = "Hammer Curl",
        setupTip = "Stand sideways 5–6 ft away and keep upper arms pinned to your sides.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    CONCENTRATION_CURL(
        muscleGroup = MuscleGroup.BICEPS,
        displayName = "Concentration Curl",
        setupTip = "Sit angled toward camera so shoulder, braced elbow, and wrist are clear.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    PREACHER_CURL(
        muscleGroup = MuscleGroup.BICEPS,
        displayName = "Preacher Curl",
        setupTip = "Place camera sideways to the preacher bench showing full elbow range.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    INCLINE_DUMBBELL_CURL(
        muscleGroup = MuscleGroup.BICEPS,
        displayName = "Incline DB Curl",
        setupTip = "Sit on a 45° incline bench sideways to camera; avoid swinging elbows forward.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    BARBELL_CURL(
        muscleGroup = MuscleGroup.BICEPS,
        displayName = "Barbell Curl",
        setupTip = "Stand sideways 5–6 ft away; keep elbows pinned without leaning back.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    EZ_BAR_CURL(
        muscleGroup = MuscleGroup.BICEPS,
        displayName = "EZ-Bar Curl",
        setupTip = "Stand sideways 5–6 ft away showing hip, shoulder, elbow, and wrist.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    CABLE_BICEP_CURL(
        muscleGroup = MuscleGroup.BICEPS,
        displayName = "Cable Curl",
        setupTip = "Stand sideways to the low cable pulley with upper arms fixed at sides.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    REVERSE_CURL(
        muscleGroup = MuscleGroup.BICEPS,
        displayName = "Reverse Curl",
        setupTip = "Use overhand grip sideways to camera; curl cleanly without elbow drift.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    CHIN_UP(
        muscleGroup = MuscleGroup.BICEPS,
        displayName = "Chin-Up",
        setupTip = "Place phone back far enough to see overhead hang down to hips.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),

    // =========================================================================
    // 5. SHOULDER (10)
    // =========================================================================
    SHOULDER_PRESS(
        muscleGroup = MuscleGroup.SHOULDER,
        displayName = "Shoulder Press",
        setupTip = "Step back so raised hands stay inside frame at full overhead lockout.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    ARNOLD_PRESS(
        muscleGroup = MuscleGroup.SHOULDER,
        displayName = "Arnold Press",
        setupTip = "Stand facing/45° to camera with full headroom for overhead lockout.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    DUMBBELL_PUSH_PRESS(
        muscleGroup = MuscleGroup.SHOULDER,
        displayName = "DB Push Press",
        setupTip = "Stand 6 ft back showing full body drive and overhead lockout.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PRESS_LOCKOUT
    ),
    LATERAL_RAISE(
        muscleGroup = MuscleGroup.SHOULDER,
        displayName = "Lateral Raise",
        setupTip = "Face camera straight on 6 ft back so both arms fit at shoulder height.",
        primaryMetricLabel = "Arm Raise",
        pattern = MovementPattern.ARM_RAISE_FLY
    ),
    CABLE_LATERAL_RAISE(
        muscleGroup = MuscleGroup.SHOULDER,
        displayName = "Cable Lateral Raise",
        setupTip = "Face camera 6 ft back with working arm clearly visible.",
        primaryMetricLabel = "Arm Raise",
        pattern = MovementPattern.ARM_RAISE_FLY
    ),
    FRONT_RAISE(
        muscleGroup = MuscleGroup.SHOULDER,
        displayName = "Front Raise",
        setupTip = "Stand sideways 6 ft away so torso stability and arm height are clear.",
        primaryMetricLabel = "Arm Raise",
        pattern = MovementPattern.ARM_RAISE_FLY
    ),
    BENT_OVER_REAR_DELT_FLY(
        muscleGroup = MuscleGroup.SHOULDER,
        displayName = "Rear Delt Fly",
        setupTip = "Hinge forward sideways to camera and sweep arms out with soft elbows.",
        primaryMetricLabel = "Arm Sweep",
        pattern = MovementPattern.ARM_RAISE_FLY
    ),
    REVERSE_PEC_DECK(
        muscleGroup = MuscleGroup.SHOULDER,
        displayName = "Reverse Pec Deck",
        setupTip = "Position camera at a 45° side/overhead angle showing arm sweep.",
        primaryMetricLabel = "Arm Sweep",
        pattern = MovementPattern.ARM_RAISE_FLY
    ),
    UPRIGHT_ROW(
        muscleGroup = MuscleGroup.SHOULDER,
        displayName = "Upright Row",
        setupTip = "Face camera straight on 5–6 ft away showing hips, shoulders, and elbows.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.CURL_OR_ROW_FLEXION
    ),
    PIKE_PUSH_UP(
        muscleGroup = MuscleGroup.SHOULDER,
        displayName = "Pike Push-Up",
        setupTip = "Set phone low to your side showing inverted V pike and elbow bend.",
        primaryMetricLabel = "Elbow Angle",
        pattern = MovementPattern.PUSH_UP_LINE
    ),

    // =========================================================================
    // 6. LEGS (10)
    // =========================================================================
    SQUAT(
        muscleGroup = MuscleGroup.LEGS,
        displayName = "Squat",
        setupTip = "Place phone 6–8 ft away at a 45°–90° side angle showing full body.",
        primaryMetricLabel = "Knee Angle",
        pattern = MovementPattern.SQUAT_OR_LUNGE
    ),
    GOBLET_SQUAT(
        muscleGroup = MuscleGroup.LEGS,
        displayName = "Goblet Squat",
        setupTip = "Stand 6–8 ft sideways; keep chest tall and sink hips below parallel.",
        primaryMetricLabel = "Knee Angle",
        pattern = MovementPattern.SQUAT_OR_LUNGE
    ),
    SUMO_SQUAT(
        muscleGroup = MuscleGroup.LEGS,
        displayName = "Sumo Squat",
        setupTip = "Stand wide-stanced 6–8 ft away; keep torso upright and knees tracking toes.",
        primaryMetricLabel = "Knee Angle",
        pattern = MovementPattern.SQUAT_OR_LUNGE
    ),
    BULGARIAN_SPLIT_SQUAT(
        muscleGroup = MuscleGroup.LEGS,
        displayName = "Bulgarian Split Squat",
        setupTip = "Elevate back foot on bench sideways to camera; drop hips straight down.",
        primaryMetricLabel = "Knee Angle",
        pattern = MovementPattern.SQUAT_OR_LUNGE
    ),
    LUNGE(
        muscleGroup = MuscleGroup.LEGS,
        displayName = "Forward Lunge",
        setupTip = "Place phone sideways showing your full stride from head to ankles.",
        primaryMetricLabel = "Knee Angle",
        pattern = MovementPattern.SQUAT_OR_LUNGE
    ),
    REVERSE_LUNGE(
        muscleGroup = MuscleGroup.LEGS,
        displayName = "Reverse Lunge",
        setupTip = "Step back smoothly sideways to camera keeping front torso upright.",
        primaryMetricLabel = "Knee Angle",
        pattern = MovementPattern.SQUAT_OR_LUNGE
    ),
    STEP_UP(
        muscleGroup = MuscleGroup.LEGS,
        displayName = "Bench Step-Up",
        setupTip = "Place camera sideways to the box/bench showing full knee extension at top.",
        primaryMetricLabel = "Knee Angle",
        pattern = MovementPattern.SQUAT_OR_LUNGE
    ),
    ROMANIAN_DEADLIFT(
        muscleGroup = MuscleGroup.LEGS,
        displayName = "Romanian Deadlift",
        setupTip = "Stand sideways 6–7 ft away showing shoulders, hips, knees, and ankles.",
        primaryMetricLabel = "Hip Hinge",
        pattern = MovementPattern.HIP_HINGE
    ),
    GOOD_MORNING(
        muscleGroup = MuscleGroup.LEGS,
        displayName = "Good Morning",
        setupTip = "Stand sideways 6–7 ft away; hinge hips back with soft knees and flat back.",
        primaryMetricLabel = "Hip Hinge",
        pattern = MovementPattern.HIP_HINGE
    ),
    WALL_SIT(
        muscleGroup = MuscleGroup.LEGS,
        displayName = "Wall Sit",
        setupTip = "Place phone sideways showing back against wall and knees at 90°.",
        primaryMetricLabel = "Knee Angle",
        pattern = MovementPattern.ISOMETRIC_HOLD,
        isHoldExercise = true
    );

    companion object {
        fun forMuscleGroup(group: MuscleGroup): List<ExerciseType> =
            entries.filter { it.muscleGroup == group }
    }
}

enum class FeedbackSeverity {
    INFO,
    GOOD,
    WARNING,
    CORRECTION
}

data class FormAnalysisState(
    val exercise: ExerciseType = ExerciseType.PUSH_UP,
    val repCount: Int = 0,
    /** Reps completed with no form fault flagged along the way (subset of [repCount]). */
    val cleanRepCount: Int = 0,
    val holdSeconds: Int = 0,
    val phaseLabel: String = "Position yourself in frame",
    val primaryAngleDeg: Float? = null,
    val formScore: Int = 100,
    val feedbackSeverity: FeedbackSeverity = FeedbackSeverity.INFO,
    val feedbackMessage: String = "Step back until your body is visible",
    val jointHighlights: Map<Int, FeedbackSeverity> = emptyMap(),
    val bodyVisible: Boolean = false
)
