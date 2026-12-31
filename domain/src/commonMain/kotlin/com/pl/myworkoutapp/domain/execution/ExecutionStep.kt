package com.pl.myworkoutapp.domain.execution

import com.pl.myworkoutapp.domain.model.exercise.Exercise
import com.pl.myworkoutapp.domain.model.exercise.Quantity

/*
TODO - docelowo do dodania kiedyś:
    data class CircuitStart(
        val name: String
    ) : ExecutionStep

    data class CircuitEnd(
        val name: String
    ) : ExecutionStep
}
*/

/**
 * Znormalizowany execution plan.
 * Odpowiada za:
 * reprezentację pojedynczego kroku runtime workflow
 *
 * Przykłady:
 * Exercise
 * Rest
 * później:
 * CircuitStart
 * CircuitEnd
 * Warmup
 * Cooldown
 *
 * To NIE jest model domenowy.
 * To runtime instruction dla engine.
 */
sealed interface ExecutionStep {

    /** Krok stanowiący ćwiczenie do wykonania z określoną ilością. */
    data class ExerciseStep(
        val exercise: Exercise,
        val quantity: Quantity,
        val intervalSeconds: Int? = null,
    ) : ExecutionStep

    /** Krok stanowiący przerwę o zadanej liczbie sekund. */
    data class RestStep(
        val durationSeconds: Int,
        val intervalSeconds: Int? = null,
    ) : ExecutionStep
}
