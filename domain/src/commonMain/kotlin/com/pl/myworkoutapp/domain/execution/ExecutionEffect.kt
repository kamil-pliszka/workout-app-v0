package com.pl.myworkoutapp.domain.execution

import com.pl.myworkoutapp.domain.execution.SoundType

sealed interface ExecutionEffect {
    data class Vibrate(
        val durationMs: Long = 200
    ) : ExecutionEffect
    data class PlaySound(
        val type: SoundType
    ) : ExecutionEffect
    data class KeepScreenOn(
        val enabled: Boolean
    ) : ExecutionEffect
    data class Speak(
        val text: SpeechText
    ) : ExecutionEffect
}

