package com.gymform.trainer.ui

import android.app.Activity
import android.util.Log
import android.view.WindowManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gymform.trainer.biomechanics.ExerciseType
import com.gymform.trainer.biomechanics.FeedbackSeverity
import com.gymform.trainer.biomechanics.MuscleGroup
import com.gymform.trainer.pose.CameraPoseAnalyzer
import com.gymform.trainer.pose.PoseFrame
import com.gymform.trainer.pose.PoseLandmarkerHelper
import com.gymform.trainer.ui.components.ExercisePickerSheet
import com.gymform.trainer.ui.components.PoseOverlay
import com.gymform.trainer.ui.theme.GymAmber
import com.gymform.trainer.ui.theme.GymBackground
import com.gymform.trainer.ui.theme.GymCyan
import com.gymform.trainer.ui.theme.GymLime
import com.gymform.trainer.ui.theme.GymRed
import com.gymform.trainer.ui.theme.GymSurface
import com.gymform.trainer.ui.theme.GymSurfaceElevated
import com.gymform.trainer.ui.theme.GymTextPrimary
import com.gymform.trainer.ui.theme.GymTextSecondary
import java.util.concurrent.Executors
import kotlin.math.roundToInt

@Composable
fun TrainerScreen(
    viewModel: TrainerViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val poseHelper = remember {
        PoseLandmarkerHelper(
            context = context.applicationContext,
            listener = object : PoseLandmarkerHelper.LandmarkerListener {
                override fun onPoseDetected(frame: PoseFrame) {
                    viewModel.onPoseFrame(frame)
                }

                override fun onPoseError(message: String) {
                    viewModel.onDetectorError(message)
                }
            }
        )
    }
    val poseAnalyzer = remember {
        CameraPoseAnalyzer(poseHelper, isFrontCamera = uiState.isFrontCamera)
    }

    DisposableEffect(Unit) {
        onDispose {
            poseHelper.close()
            analysisExecutor.shutdown()
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    LaunchedEffect(uiState.isFrontCamera, lifecycleOwner) {
        poseAnalyzer.isFrontCamera = uiState.isFrontCamera
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also {
                        it.setAnalyzer(analysisExecutor, poseAnalyzer)
                    }

                val selector = if (uiState.isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageAnalysis
                )
            } catch (e: Exception) {
                Log.e("TrainerScreen", "Camera binding failed", e)
                viewModel.onDetectorError("Camera failed to start: ${e.localizedMessage}")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GymBackground)
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        PoseOverlay(
            poseFrame = uiState.latestPoseFrame,
            jointHighlights = uiState.analysis.jointHighlights,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(225.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                    )
                )
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(250.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))
                    )
                )
        )

        // Top HUD: Brand + Controls + Muscle Groups + 5 Exercises in selected group
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "FormCoach AI",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = GymTextPrimary
                    )
                    Text(
                        text = "${uiState.selectedMuscleGroup.displayName} • ${uiState.selectedExercise.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GymLime
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudCircleButton(
                        icon = Icons.Rounded.Apps,
                        contentDescription = "All 60 exercises",
                        tint = GymCyan,
                        onClick = { viewModel.setExerciseLibraryVisible(true) }
                    )
                    HudCircleButton(
                        icon = if (uiState.isVoiceMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (uiState.isVoiceMuted) "Unmute voice coach" else "Mute voice coach",
                        tint = if (uiState.isVoiceMuted) GymTextSecondary else GymLime,
                        onClick = viewModel::toggleVoiceMuted
                    )
                    HudCircleButton(
                        icon = Icons.Rounded.Cameraswitch,
                        contentDescription = "Switch camera",
                        tint = GymTextPrimary,
                        onClick = viewModel::toggleCamera
                    )
                    HudCircleButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Reset counter",
                        tint = GymTextPrimary,
                        onClick = viewModel::resetSession
                    )
                }
            }

            // Row 1: 6 Muscle Groups
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MuscleGroup.entries.forEach { group ->
                    val selected = group == uiState.selectedMuscleGroup
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectMuscleGroup(group) },
                        label = {
                            Text(
                                text = group.displayName,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = GymSurface.copy(alpha = 0.85f),
                            labelColor = GymTextPrimary,
                            selectedContainerColor = GymLime,
                            selectedLabelColor = GymBackground
                        ),
                        border = null
                    )
                }
            }

            // Row 2: 5 Exercises for the selected Muscle Group
            val groupExercises = remember(uiState.selectedMuscleGroup) {
                ExerciseType.forMuscleGroup(uiState.selectedMuscleGroup)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                groupExercises.forEach { exercise ->
                    val selected = exercise == uiState.selectedExercise
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectExercise(exercise) },
                        label = {
                            Text(
                                text = exercise.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = GymSurfaceElevated.copy(alpha = 0.88f),
                            labelColor = GymTextSecondary,
                            selectedContainerColor = GymCyan,
                            selectedLabelColor = GymBackground
                        ),
                        border = null
                    )
                }
            }

            if (uiState.showSetupTip) {
                Surface(
                    color = GymSurface.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = GymCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uiState.selectedExercise.setupTip,
                            style = MaterialTheme.typography.bodySmall,
                            color = GymTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss tip",
                            tint = GymTextSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { viewModel.dismissSetupTip() }
                        )
                    }
                }
            }

            uiState.detectorError?.let { errorMsg ->
                Surface(
                    color = GymRed.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMsg,
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        CoachingBottomCard(
            uiState = uiState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp)
        )

        if (uiState.showExerciseLibrary) {
            ExercisePickerSheet(
                selectedExercise = uiState.selectedExercise,
                onSelectExercise = viewModel::selectExercise,
                onDismiss = { viewModel.setExerciseLibraryVisible(false) }
            )
        }
    }
}

@Composable
private fun HudCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        color = GymSurface.copy(alpha = 0.85f),
        shape = CircleShape,
        modifier = Modifier.size(40.dp)
    ) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun CoachingBottomCard(
    uiState: TrainerUiState,
    modifier: Modifier = Modifier
) {
    val analysis = uiState.analysis
    val accentColor = when (analysis.feedbackSeverity) {
        FeedbackSeverity.GOOD -> GymLime
        FeedbackSeverity.WARNING -> GymAmber
        FeedbackSeverity.CORRECTION -> GymRed
        FeedbackSeverity.INFO -> GymCyan
    }

    val feedbackIcon = when (analysis.feedbackSeverity) {
        FeedbackSeverity.GOOD -> Icons.Rounded.CheckCircle
        FeedbackSeverity.WARNING -> Icons.Rounded.WarningAmber
        FeedbackSeverity.CORRECTION -> Icons.Rounded.ErrorOutline
        FeedbackSeverity.INFO -> Icons.Rounded.Info
    }

    Surface(
        color = GymSurface.copy(alpha = 0.92f),
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 8.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (analysis.exercise.isHoldExercise) {
                            formatDuration(analysis.holdSeconds)
                        } else {
                            analysis.repCount.toString()
                        },
                        fontSize = 42.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = GymTextPrimary,
                        lineHeight = 44.sp
                    )
                    Column(modifier = Modifier.padding(bottom = 4.dp)) {
                        Text(
                            text = if (analysis.exercise.isHoldExercise) "HOLD TIME" else "REPS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = GymTextSecondary
                        )
                        Text(
                            text = analysis.phaseLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    analysis.primaryAngleDeg?.let { angle ->
                        MetricPill(
                            label = analysis.exercise.primaryMetricLabel,
                            value = "${angle.roundToInt()}°",
                            valueColor = GymTextPrimary
                        )
                    }
                    MetricPill(
                        label = "Form Score",
                        value = "${analysis.formScore}%",
                        valueColor = accentColor
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = feedbackIcon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = analysis.feedbackMessage,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = GymTextPrimary
                )
            }
        }
    }
}

@Composable
private fun MetricPill(
    label: String,
    value: String,
    valueColor: Color
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(GymSurfaceElevated)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.End
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = GymTextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

private fun formatDuration(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return "%d:%02d".format(mins, secs)
}
