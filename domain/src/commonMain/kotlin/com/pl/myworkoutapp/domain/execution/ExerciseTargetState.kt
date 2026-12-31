package com.pl.myworkoutapp.domain.execution

/**
 * Stan celu bieżącego ćwiczenia.
 * Określa sposób odmierzania postępu ćwiczenia zależnie od jego typu ilości.
 */
sealed interface ExerciseTargetState {
    /** Odliczanie czasu pozostałego do zakończenia ćwiczenia. */
    data class Countdown(
        val remainingSeconds: Int
    ) : ExerciseTargetState

    /** Stoper odmierzający czas od rozpoczęcia ćwiczenia. */
    data class Stopwatch(
        val elapsedSeconds: Int
    ) : ExerciseTargetState

    /** Brak automatycznego odmierzania - ćwiczenie kończy użytkownik. */
    data object Manual : ExerciseTargetState
}
