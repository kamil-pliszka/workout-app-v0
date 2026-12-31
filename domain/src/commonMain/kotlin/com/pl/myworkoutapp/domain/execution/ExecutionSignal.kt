package com.pl.myworkoutapp.domain.execution

import com.pl.myworkoutapp.domain.execution.SoundType

/**
 * Sygnały efektów ubocznych wykonania treningu.
 * Emitowane przez [WorkoutExecutionEngine] i obsługiwane przez [ExecutionSignalHandler]
 * (np. wibracja, dźwięk, utrzymanie ekranu, komunikat głosowy).
 */
sealed interface ExecutionSignal {
    /** Wibracja o zadanej długości w milisekundach. */
    data class Vibrate(
        val durationMs: Long = 200
    ) : ExecutionSignal

    /** Odtworzenie dźwięku wskazanego typu. */
    data class PlaySound(
        val type: SoundType
    ) : ExecutionSignal

    /** Włączenie lub wyłączenie utrzymywania włączonego ekranu. */
    data class KeepScreenOn(
        val enabled: Boolean
    ) : ExecutionSignal

    /** Wypowiedzenie komunikatu głosowego. */
    data class Speak(
        val text: SpeechText
    ) : ExecutionSignal
}

/**
 * Treści komunikatów głosowych przekazywanych w [ExecutionSignal.Speak].
 */
sealed interface SpeechText {
    /** Informacja o osiągnięciu połowy czasu ćwiczenia. */
    data object HalfTime : SpeechText

    /** Informacja o zakończeniu przerwy. */
    data object RestFinished : SpeechText

    /** Wypowiedzenie liczby pozostałych sekund. */
    data class Countdown(
        val seconds: Int
    ) : SpeechText
}
