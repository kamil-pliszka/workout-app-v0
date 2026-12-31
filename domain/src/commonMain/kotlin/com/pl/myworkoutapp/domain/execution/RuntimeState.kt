package com.pl.myworkoutapp.domain.execution

import kotlin.time.Instant

/**
 * Stan runtime'u sesji treningowej.
 * Określa, w której fazie znajduje się aktualnie wykonywany trening.
 */
sealed interface RuntimeState

/**
 * Stan aktywnego wykonania treningu (nie wstrzymanego).
 * Obejmuje odliczanie wstępne, ćwiczenie oraz przerwę.
 */
sealed interface RunningState : RuntimeState

/**
 * Odliczanie wstępne przed rozpoczęciem kroku o indeksie [startStepIndex].
 */
data class EntryState(
    val remainingSeconds: Int,
    val startStepIndex: Int,
) : RunningState

/**
 * Trwające ćwiczenie (krok [stepIndex]) wraz z jego celem i czasem rozpoczęcia.
 */
data class ExerciseState(
    val stepIndex: Int,
    val targetState: ExerciseTargetState,
    val startTime: Instant,
) : RunningState

/**
 * Przerwa (krok [stepIndex]) z liczbą sekund pozostałych do jej końca.
 */
data class RestState(
    val stepIndex: Int,
    val remainingSeconds: Int
) : RunningState

/**
 * Trening wstrzymany (pauza). Pamięta stan sprzed pauzy, do którego wraca po wznowieniu.
 */
data class PausedState(
    val previous: RunningState,
    val pausedAt: Instant,
) : RuntimeState

/**
 * Trening zakończony - wszystkie kroki planu zostały wykonane lub pominięte.
 */
data object FinishedState : RuntimeState

/**
 * Zwraca stan aktywnego wykonania treningu.
 * Dla stanu wstrzymanego ([PausedState]) zwraca stan sprzed pauzy,
 * dla zakończonego ([FinishedState]) - null.
 */
fun RuntimeState.activeStateOrNull(): RunningState? {
    return when(this) {
        is RunningState -> this
        is PausedState -> previous
        FinishedState -> null
    }
}

/**
 * Zwraca indeks bieżącego kroku planu.
 * Dla odliczania wstępnego ([EntryState]), stanu zakończonego oraz braku aktywnego
 * stanu zwraca null.
 */
fun RuntimeState.stepIndexOrNull(): Int? {
    return when(val active = activeStateOrNull()) {
        is ExerciseState -> active.stepIndex
        is RestState -> active.stepIndex
        is EntryState -> null
        null -> null
    }
}
