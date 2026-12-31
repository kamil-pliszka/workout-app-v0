package com.pl.myworkoutapp.domain.execution

/**
 * Komendy sterujące automatem stanów wykonania treningu.
 * Opisują żądania zmiany stanu pochodzące od użytkownika lub zegara systemowego.
 */
sealed interface ExecutionCommand {
    /** Wstrzymanie treningu (pauza). */
    data object Pause : ExecutionCommand

    /** Wznowienie treningu po pauzie. */
    data object Resume : ExecutionCommand

    /** Pominięcie bieżącego kroku (np. odliczania wstępnego, ćwiczenia lub przerwy). */
    data object Skip : ExecutionCommand

    /** Sygnał upływu sekundy zegara systemowego. */
    data object Tick : ExecutionCommand

    /** Ręczne oznaczanie zakończenia ćwiczenia przez użytkownika. */
    data object FinishExercise : ExecutionCommand
}
