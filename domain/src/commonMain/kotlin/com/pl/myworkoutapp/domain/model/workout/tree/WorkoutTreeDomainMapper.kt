package com.pl.myworkoutapp.domain.model.workout.tree

import com.pl.myworkoutapp.domain.model.workout.Circuit
import com.pl.myworkoutapp.domain.model.workout.WorkoutExercise
import com.pl.myworkoutapp.domain.model.workout.WorkoutItem

/**
 * Dwukierunkowe przeliczanie płaskiej listy pozycji treningu i drzewa węzłów.
 */
fun List<WorkoutItem>.toTree(
    parent: CircuitNode? = null
): List<TreeNode> {
    return map { item ->
        when (item) {
            is WorkoutExercise -> ExerciseNode(
                parent = parent,
                exerciseId = item.exerciseId,
                quantity = item.quantity,
            )

            is Circuit -> {
                val node = CircuitNode(
                    parent = parent,
                    phase = item.phase,
                    name = item.name,
                    structure = item.structure,
                )
                node.children += item.items.toTree(node)
                node
            }
        }
    }
}

fun List<TreeNode>.toDomain(): List<WorkoutItem> =
    map { it.toDomain() }

fun TreeNode.toDomain(): WorkoutItem =
    when (this) {
        is ExerciseNode -> WorkoutExercise(
            exerciseId = exerciseId,
            quantity = quantity,
        )

        is CircuitNode -> Circuit(
            phase = phase,
            name = name,
            structure = structure,
            items = children.toDomain()
        )
    }
