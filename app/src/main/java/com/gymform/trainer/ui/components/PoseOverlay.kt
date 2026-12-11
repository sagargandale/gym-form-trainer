package com.gymform.trainer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import com.gymform.trainer.biomechanics.FeedbackSeverity
import com.gymform.trainer.biomechanics.LandmarkIndex
import com.gymform.trainer.pose.PoseFrame
import com.gymform.trainer.ui.theme.GymAmber
import com.gymform.trainer.ui.theme.GymCyan
import com.gymform.trainer.ui.theme.GymLime
import com.gymform.trainer.ui.theme.GymRed
import kotlin.math.max

/**
 * Draws the live 33-point skeleton aligned with CameraX [androidx.camera.view.PreviewView.ScaleType.FILL_CENTER],
 * highlighting joints that need form adjustments.
 */
@Composable
fun PoseOverlay(
    poseFrame: PoseFrame?,
    jointHighlights: Map<Int, FeedbackSeverity>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val frame = poseFrame ?: return@Canvas
        val landmarks = frame.landmarks
        if (landmarks.isEmpty() || frame.imageWidth <= 0 || frame.imageHeight <= 0) return@Canvas

        // Match PreviewView.ScaleType.FILL_CENTER scaling math
        val scale = max(
            size.width / frame.imageWidth.toFloat(),
            size.height / frame.imageHeight.toFloat()
        )
        val scaledWidth = frame.imageWidth * scale
        val scaledHeight = frame.imageHeight * scale
        val offsetX = (size.width - scaledWidth) / 2f
        val offsetY = (size.height - scaledHeight) / 2f

        fun toScreenOffset(index: Int): Offset? {
            val pt = landmarks.getOrNull(index) ?: return null
            if (pt.visibility < 0.35f) return null
            return Offset(
                x = pt.x * scaledWidth + offsetX,
                y = pt.y * scaledHeight + offsetY
            )
        }

        // Draw skeleton bones
        for ((startIdx, endIdx) in LandmarkIndex.SKELETON_CONNECTIONS) {
            val start = toScreenOffset(startIdx) ?: continue
            val end = toScreenOffset(endIdx) ?: continue

            val severity = worstSeverity(
                jointHighlights[startIdx],
                jointHighlights[endIdx]
            )
            val boneColor = severityColor(severity, defaultColor = GymCyan.copy(alpha = 0.8f))

            drawLine(
                color = boneColor,
                start = start,
                end = end,
                strokeWidth = 7f,
                cap = StrokeCap.Round
            )
        }

        // Draw major body landmarks (skip fine facial landmarks 1..10 for cleaner gym view)
        for (idx in 11 until landmarks.size) {
            val point = toScreenOffset(idx) ?: continue
            val highlight = jointHighlights[idx]
            val dotColor = severityColor(highlight, defaultColor = Color.White)

            if (highlight == FeedbackSeverity.CORRECTION || highlight == FeedbackSeverity.WARNING) {
                drawCircle(
                    color = dotColor.copy(alpha = 0.32f),
                    radius = 22f,
                    center = point
                )
            }

            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = 10f,
                center = point
            )
            drawCircle(
                color = dotColor,
                radius = 7f,
                center = point
            )
        }
    }
}

private fun worstSeverity(a: FeedbackSeverity?, b: FeedbackSeverity?): FeedbackSeverity? {
    val order = listOf(
        FeedbackSeverity.CORRECTION,
        FeedbackSeverity.WARNING,
        FeedbackSeverity.GOOD,
        FeedbackSeverity.INFO
    )
    return order.firstOrNull { it == a || it == b }
}

private fun severityColor(severity: FeedbackSeverity?, defaultColor: Color): Color {
    return when (severity) {
        FeedbackSeverity.GOOD -> GymLime
        FeedbackSeverity.WARNING -> GymAmber
        FeedbackSeverity.CORRECTION -> GymRed
        FeedbackSeverity.INFO -> GymCyan
        null -> defaultColor
    }
}
