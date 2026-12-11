package com.gymform.trainer.ui.components

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import com.gymform.trainer.ui.theme.GymBackground
import com.gymform.trainer.ui.theme.GymLime
import com.gymform.trainer.ui.theme.GymSurface
import com.gymform.trainer.ui.theme.GymTextPrimary
import com.gymform.trainer.ui.theme.GymTextSecondary

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CameraPermissionGate(
    content: @Composable () -> Unit
) {
    val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA)
    var hasRequestedOnce by rememberSaveable { mutableStateOf(false) }

    if (cameraPermissionState.status.isGranted) {
        content()
        return
    }

    val context = LocalContext.current
    val isPermanentlyDenied =
        hasRequestedOnce && !cameraPermissionState.status.shouldShowRationale

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GymBackground)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = GymSurface,
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(GymLime.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPermanentlyDenied) Icons.Rounded.Videocam else Icons.Rounded.FitnessCenter,
                        contentDescription = null,
                        tint = GymLime,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Text(
                    text = "Real-Time AI Form Coach",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = GymTextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = if (isPermanentlyDenied) {
                        "Camera access was disabled. Enable camera permission in App Settings so FormCoach AI can analyze your posture in real time."
                    } else {
                        "Allow camera access to track your joints, count reps automatically, and get instant posture corrections. All video is processed 100% on your device — nothing is recorded or uploaded."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = GymTextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        if (isPermanentlyDenied) {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                            context.startActivity(intent)
                        } else {
                            hasRequestedOnce = true
                            cameraPermissionState.launchPermissionRequest()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GymLime,
                        contentColor = GymBackground
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = if (isPermanentlyDenied) "Open App Settings" else "Grant Camera Permission",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
