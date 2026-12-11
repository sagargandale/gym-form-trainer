package com.gymform.trainer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.gymform.trainer.audio.VoiceCoach
import com.gymform.trainer.biomechanics.ExerciseType
import com.gymform.trainer.biomechanics.FormAnalysisState
import com.gymform.trainer.biomechanics.FormAnalyzer
import com.gymform.trainer.biomechanics.MuscleGroup
import com.gymform.trainer.pose.PoseFrame
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class TrainerUiState(
    val selectedMuscleGroup: MuscleGroup = MuscleGroup.CHEST,
    val selectedExercise: ExerciseType = ExerciseType.PUSH_UP,
    val analysis: FormAnalysisState = FormAnalysisState(
        exercise = ExerciseType.PUSH_UP,
        feedbackMessage = ExerciseType.PUSH_UP.setupTip
    ),
    val latestPoseFrame: PoseFrame? = null,
    val isFrontCamera: Boolean = true,
    val isVoiceMuted: Boolean = false,
    val showSetupTip: Boolean = true,
    val showExerciseLibrary: Boolean = false,
    val detectorError: String? = null
)

class TrainerViewModel(application: Application) : AndroidViewModel(application) {

    private val formAnalyzer = FormAnalyzer(ExerciseType.PUSH_UP)
    private val voiceCoach = VoiceCoach(application)

    private val _uiState = MutableStateFlow(TrainerUiState())
    val uiState: StateFlow<TrainerUiState> = _uiState.asStateFlow()

    fun onPoseFrame(frame: PoseFrame) {
        val analysis = formAnalyzer.analyze(frame)
        voiceCoach.onAnalysisUpdate(
            repCount = analysis.repCount,
            holdSeconds = analysis.holdSeconds,
            isHoldExercise = analysis.exercise.isHoldExercise,
            severity = analysis.feedbackSeverity,
            message = analysis.feedbackMessage,
            bodyVisible = analysis.bodyVisible
        )

        _uiState.update { current ->
            current.copy(
                analysis = analysis,
                latestPoseFrame = frame,
                detectorError = null
            )
        }
    }

    fun onDetectorError(message: String) {
        _uiState.update { it.copy(detectorError = message) }
    }

    fun selectMuscleGroup(group: MuscleGroup) {
        val currentGroup = _uiState.value.selectedMuscleGroup
        if (currentGroup == group) return
        val firstExercise = ExerciseType.forMuscleGroup(group).first()
        selectExercise(firstExercise)
    }

    fun selectExercise(exercise: ExerciseType) {
        formAnalyzer.setExercise(exercise)
        voiceCoach.resetTracking()
        _uiState.update {
            it.copy(
                selectedMuscleGroup = exercise.muscleGroup,
                selectedExercise = exercise,
                showExerciseLibrary = false,
                analysis = FormAnalysisState(
                    exercise = exercise,
                    feedbackMessage = exercise.setupTip
                )
            )
        }
    }

    fun setExerciseLibraryVisible(visible: Boolean) {
        _uiState.update { it.copy(showExerciseLibrary = visible) }
    }

    fun resetSession() {
        formAnalyzer.resetSession()
        voiceCoach.resetTracking()
        _uiState.update { current ->
            current.copy(
                analysis = FormAnalysisState(
                    exercise = current.selectedExercise,
                    feedbackMessage = "Session reset — ready when you are"
                )
            )
        }
    }

    fun toggleCamera() {
        _uiState.update { it.copy(isFrontCamera = !it.isFrontCamera, latestPoseFrame = null) }
    }

    fun toggleVoiceMuted() {
        val nextMuted = !_uiState.value.isVoiceMuted
        voiceCoach.isMuted = nextMuted
        _uiState.update { it.copy(isVoiceMuted = nextMuted) }
    }

    fun dismissSetupTip() {
        _uiState.update { it.copy(showSetupTip = false) }
    }

    override fun onCleared() {
        super.onCleared()
        voiceCoach.shutdown()
    }
}
