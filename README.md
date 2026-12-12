# FormCoach AI — Real-Time Android Gym Form Trainer

An on-device Android fitness trainer built with **Kotlin**, **Jetpack Compose**, **CameraX**, **MediaPipe Pose Landmarker**, and **Android Text-to-Speech**. It requests camera permission, tracks 33 body landmarks in real time, renders a color-coded skeleton overlay, counts reps (or hold seconds), and delivers instant visual + spoken form corrections.

## Supported Muscle Groups & Exercises (6 Groups × 10 = 60)

- **Chest (10)**: Push-Up, Incline Push-Up, Decline Push-Up, Wide Push-Up, DB Bench Press, Incline DB Press, Barbell Bench Press, Chest Dip, DB Chest Fly, Cable Crossover
- **Triceps (10)**: Tricep Dip, Bench Dip, Overhead Extension, 1-Arm Overhead Ext, Tricep Kickback, Cable Pushdown, Rope Pushdown, Diamond Push-Up, Close-Grip Bench, Skull Crusher
- **Back (10)**: Bent-Over Row, Single-Arm Row, Pendlay Row, T-Bar Row, Seated Cable Row, Pull-Up, Wide Pull-Up, Lat Pulldown, Face Pull, Superman Hold
- **Biceps (10)**: Bicep Curl, Hammer Curl, Concentration Curl, Preacher Curl, Incline DB Curl, Barbell Curl, EZ-Bar Curl, Cable Curl, Reverse Curl, Chin-Up
- **Shoulder (10)**: Shoulder Press, Arnold Press, DB Push Press, Lateral Raise, Cable Lateral Raise, Front Raise, Rear Delt Fly, Reverse Pec Deck, Upright Row, Pike Push-Up
- **Legs (10)**: Squat, Goblet Squat, Sumo Squat, Bulgarian Split Squat, Forward Lunge, Reverse Lunge, Bench Step-Up, Romanian Deadlift, Good Morning, Wall Sit

## How to Build & Run

1. Open the project root in Android Studio (or build with Gradle).
2. `app/build.gradle.kts` auto-downloads `pose_landmarker_lite.task` into `app/src/main/assets/` on first build (`downloadPoseModel`).
3. Run unit tests: `gradle testDebugUnitTest`.
4. Build & install on a connected device (`minSdk 24`): `gradle assembleDebug` then `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

## Analysis behavior

- **Side locking:** the analyzer tracks one body side and only switches when the other side is clearly more visible, so angles don't jump between limbs.
- **Frame-rate independent smoothing:** joint angles use a time-constant EMA, so behavior matches at 15, 30 or 60 FPS.
- **Lost tracking:** if the body is out of frame for more than 1.5 s mid-rep, that rep is abandoned instead of counting later.
- **In-frame check:** landmarks outside the camera image are treated as not visible.
- **Clean reps:** `FormAnalysisState.cleanRepCount` counts reps with no flagged fault (a subset of `repCount`).
