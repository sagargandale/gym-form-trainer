package com.gymform.trainer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.gymform.trainer.ui.TrainerScreen
import com.gymform.trainer.ui.components.CameraPermissionGate
import com.gymform.trainer.ui.theme.GymFormTrainerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GymFormTrainerTheme {
                CameraPermissionGate {
                    TrainerScreen()
                }
            }
        }
    }
}
