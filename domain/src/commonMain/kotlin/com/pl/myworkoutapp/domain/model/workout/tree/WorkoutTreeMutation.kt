package com.pl.myworkoutapp.domain.model.workout.tree

import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.workout.CircuitStructure
import com.pl.myworkoutapp.domain.model.workout.Phase

/**
 * Zamknięty zbiór operacji modyfikujących drzewo treningu.
 *
 * Mutacje opisują wyłącznie dane domenowe - nie przenoszą modeli prezentacji.
 */
sealed interface WorkoutTreeMutation {

    data class Move(
        val draggedKey: Int,
        val targetKey: Int,
        val position: DropPosition
    ) : WorkoutTreeMutation

    data class InsertExercise(
        val key: Int,
        val exerciseId: ExerciseId,
        val quantity: Quantity,
        val targetKey: Int?,
        val position: DropPosition
    ) : WorkoutTreeMutation

    data class InsertCircuit(
        val key: Int,
        val phase: Phase,
        val name: String?,
        val structure: CircuitStructure,
        val targetKey: Int?,
        val position: DropPosition
    ) : WorkoutTreeMutation

    data class Delete(
        val key: Int
    ) : WorkoutTreeMutation

    data class ReplaceExercise(
        val key: Int,
        val exerciseId: ExerciseId,
        val quantity: Quantity
    ) : WorkoutTreeMutation
}
