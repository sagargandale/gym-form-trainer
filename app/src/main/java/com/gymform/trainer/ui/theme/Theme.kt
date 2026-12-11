package com.gymform.trainer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val GymBackground = Color(0xFF0B0F14)
val GymSurface = Color(0xFF141B24)
val GymSurfaceElevated = Color(0xFF1D2633)
val GymLime = Color(0xFFA3E635)
val GymCyan = Color(0xFF38BDF8)
val GymAmber = Color(0xFFFBBF24)
val GymRed = Color(0xFFEF4444)
val GymTextPrimary = Color(0xFFF8FAFC)
val GymTextSecondary = Color(0xFF94A3B8)

private val GymDarkColorScheme = darkColorScheme(
    primary = GymLime,
    onPrimary = Color(0xFF0A1402),
    secondary = GymCyan,
    onSecondary = Color(0xFF031926),
    background = GymBackground,
    onBackground = GymTextPrimary,
    surface = GymSurface,
    onSurface = GymTextPrimary,
    surfaceVariant = GymSurfaceElevated,
    onSurfaceVariant = GymTextSecondary,
    error = GymRed,
    onError = Color.White
)

@Composable
fun GymFormTrainerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GymDarkColorScheme,
        content = content
    )
}
