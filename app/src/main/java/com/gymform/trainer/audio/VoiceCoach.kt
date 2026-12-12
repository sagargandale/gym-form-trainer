package com.gymform.trainer.audio

import android.content.Context
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import com.gymform.trainer.biomechanics.FeedbackSeverity
import java.util.Locale

/**
 * Provides real-time spoken coaching cues via Android [TextToSpeech] with cooldown throttling
 * so continuous camera frames never flood the audio queue.
 */
class VoiceCoach(context: Context) {

    private var tts: TextToSpeech? = null
    @Volatile
    private var isReady = false

    @Volatile
    var isMuted: Boolean = false

    private var lastSpokenCue: String = ""
    private var lastCueTimeMs: Long = 0L
    private var lastAnnouncedRep: Int = 0
    private var lastAnnouncedHoldMilestone: Int = 0

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                tts?.setSpeechRate(1.05f)
                isReady = true
            }
        }
    }

    @Synchronized
    fun onAnalysisUpdate(
        repCount: Int,
        holdSeconds: Int,
        isHoldExercise: Boolean,
        severity: FeedbackSeverity,
        message: String,
        bodyVisible: Boolean
    ) {
        if (isMuted || !isReady || !bodyVisible) return

        val now = SystemClock.uptimeMillis()

        // 1. Announce completed reps immediately
        if (!isHoldExercise && repCount > lastAnnouncedRep) {
            lastAnnouncedRep = repCount
            val repText = if (severity == FeedbackSeverity.WARNING) {
                "Rep $repCount. $message"
            } else {
                "Rep $repCount"
            }
            speak(repText, queueFlush = true)
            lastSpokenCue = message
            lastCueTimeMs = now
            return
        }

        // 2. Announce plank hold milestones every 10 seconds
        if (isHoldExercise && holdSeconds >= 10 && holdSeconds / 10 > lastAnnouncedHoldMilestone) {
            lastAnnouncedHoldMilestone = holdSeconds / 10
            speak("$holdSeconds seconds", queueFlush = false)
            lastCueTimeMs = now
            return
        }

        // 3. Speak form corrections with cooldown throttling
        if (severity == FeedbackSeverity.CORRECTION || severity == FeedbackSeverity.WARNING) {
            val enoughTimeElapsed = now - lastCueTimeMs >= CORRECTION_COOLDOWN_MS
            val cueChanged = message != lastSpokenCue && now - lastCueTimeMs >= MIN_SWITCH_MS
            if (enoughTimeElapsed || cueChanged) {
                speak(message, queueFlush = true)
                lastSpokenCue = message
                lastCueTimeMs = now
            }
        }
    }

    @Synchronized
    fun resetTracking() {
        lastSpokenCue = ""
        lastCueTimeMs = 0L
        lastAnnouncedRep = 0
        lastAnnouncedHoldMilestone = 0
    }

    private fun speak(text: String, queueFlush: Boolean) {
        val mode = if (queueFlush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts?.speak(text, mode, null, "coach_${SystemClock.uptimeMillis()}")
    }

    fun shutdown() {
        isReady = false
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    companion object {
        private const val CORRECTION_COOLDOWN_MS = 3800L
        private const val MIN_SWITCH_MS = 1800L
    }
}
