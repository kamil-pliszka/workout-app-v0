package com.pl.myworkoutapp.domain.execution

/**
 * Obsługuje sygnały wykonania treningu ([ExecutionSignal]).
 * Przekazuje je do neutralnej platformowej abstrakcji ([PlatformEffects]).
 */
class ExecutionSignalHandler(
    private val effects: PlatformEffects,
) {
    suspend fun handle(signal: ExecutionSignal) {
        when (signal) {
            is ExecutionSignal.Vibrate -> {
                effects.vibrate(signal.durationMs)
            }
            is ExecutionSignal.PlaySound -> {
                effects.playSound(signal.type)
            }
            is ExecutionSignal.KeepScreenOn -> {
                effects.keepScreenOn(signal.enabled)
            }
            is ExecutionSignal.Speak -> {
                effects.speak(signal.text.resolveText())
            }
        }
    }

    private suspend fun SpeechText.resolveText(): String {
        return when (this) {
            is SpeechText.Countdown -> this.seconds.toString()
            SpeechText.HalfTime -> "Half time"
            SpeechText.RestFinished -> "Rest finished"
        }
    }
}
