package com.pl.myworkoutapp.ui.workouts.tree

import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseRegistry
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.toBuiltInExerciseId
import com.pl.myworkoutapp.domain.model.workout.tree.WorkoutTreeMutation
import com.pl.myworkoutapp.domain.model.workout.tree.WorkoutTreeMutator
import com.pl.myworkoutapp.domain.model.workout.tree.WorkoutTreeNormalizer
import com.pl.myworkoutapp.domain.model.workout.tree.WorkoutTreePolicy
import com.pl.myworkoutapp.ui.common.EmptyUiText
import com.pl.myworkoutapp.ui.common.UiImage
import com.pl.myworkoutapp.ui.workouts.ExerciseUiItem
import com.pl.myworkoutapp.ui.workouts.WorkoutWithExercisesUiModel
import com.pl.myworkoutapp.ui.workouts.toUiBase

/**
 * Adapter warstwy prezentacji dla domenowych mutacji drzewa treningu.
 *
 * Przelicza stan UI na drzewo domenowe, stosuje reguły i mutację, a wynik
 * przelicza z powrotem na płaską listę modeli UI.
 */
class WorkoutTreeMutationHandler(
    private val policy: WorkoutTreePolicy = WorkoutTreePolicy(),
    private val mutator: WorkoutTreeMutator = WorkoutTreeMutator(),
    private val normalizer: WorkoutTreeNormalizer = WorkoutTreeNormalizer(),
) {
    /**
     * @param newExerciseUi opcjonalny szablon prezentacji nowego ćwiczenia (nazwa,
     * obraz); mutacja domenowa przenosi wyłącznie dane domenowe.
     */
    fun apply(
        workout: WorkoutWithExercisesUiModel,
        mutation: WorkoutTreeMutation,
        newExerciseUi: ExerciseUiItem? = null,
    ): WorkoutWithExercisesUiModel {
        val tree = workout.items.toDomainTree()

        if (!policy.canApply(tree, mutation)) return workout

        val mutated = mutator.apply(tree, mutation)
        val exerciseUi = exerciseUiResolver(workout, newExerciseUi)
        return workout.copy(
            items = mutated.toUiItems(normalizer, exerciseUi)
        )
    }

    private fun exerciseUiResolver(
        workout: WorkoutWithExercisesUiModel,
        newExerciseUi: ExerciseUiItem?,
    ): (ExerciseId, Quantity) -> ExerciseUiItem {
        val templates = workout.items
            .filterIsInstance<ExerciseUiItem>()
            .associateBy { it.exerciseId }

        return { exerciseId, quantity ->
            val template = templates[exerciseId]
                ?: newExerciseUi?.takeIf { it.exerciseId == exerciseId }
            if (template != null) {
                template.copy(
                    exerciseId = exerciseId,
                    quantityType = quantity.type,
                    quantityValue = quantity.value,
                )
            } else {
                defaultExerciseUiItem(exerciseId, quantity)
            }
        }
    }
}

private fun defaultExerciseUiItem(
    exerciseId: ExerciseId,
    quantity: Quantity,
): ExerciseUiItem = when (exerciseId) {
    is ExerciseId.BuiltIn -> BuiltInExerciseRegistry
        .get(exerciseId.toBuiltInExerciseId())
        .toUiBase(exerciseId, quantity)

    is ExerciseId.Custom -> ExerciseUiItem(
        exerciseId = exerciseId,
        quantityType = quantity.type,
        quantityValue = quantity.value,
        name = EmptyUiText,
        image = UiImage.Empty,
    )
}
