package com.pl.myworkoutapp.domain.execution

import com.pl.myworkoutapp.domain.model.exercise.Exercise
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import kotlin.time.Instant

/**
 * Zdarzenia wyemitowane podczas wykonywania treningu (Domain Events).
 * Reprezentują fakty, które zaszły w silniku wykonania (np. ukończenie ćwiczenia, zmiana kroku, zakończenie treningu).
 */
sealed interface ExecutionEvent {
    /**
     * Zdarzenie informujące o ukończeniu pojedynczego ćwiczenia w sesji treningowej.
     */
    data class ExerciseCompleted(
        val sessionId: Long,
        val exercise: Exercise,
        val quantity: Quantity,
        val startTime: Instant,
        val endTime: Instant,
        val progress: Float,
        val weightKg: Double,
    ) : ExecutionEvent

    data class ExerciseSkipped(
        val sessionId: Long,
        val exercise: Exercise,
        val quantity: Quantity,
        val at: Instant,
        val progress: Float,
        val weightKg: Double,
    ) : ExecutionEvent

    /**
     * Zdarzenie informujące o zakończeniu całej sesji treningowej.
     */
    data class WorkoutFinished(
        val sessionId: Long,
        val endTime: Instant,
    ) : ExecutionEvent

    /**
     * Zdarzenie informujące o rozpoczęciu nowego kroku treningu.
     */
    data class StepStarted(
        val sessionId: Long,
        val stepIndex: Int
    ) : ExecutionEvent
}
