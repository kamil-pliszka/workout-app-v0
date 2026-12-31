package com.pl.myworkoutapp.ui.workouts.tree

import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseRegistry
import com.pl.myworkoutapp.domain.model.exercise.Exercise
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.workout.Workout
import com.pl.myworkoutapp.domain.model.workout.WorkoutMetrics
import com.pl.myworkoutapp.domain.model.workout.extractExerciseIds
import com.pl.myworkoutapp.domain.model.workout.tree.CircuitNode
import com.pl.myworkoutapp.domain.model.workout.tree.ExerciseNode
import com.pl.myworkoutapp.domain.model.workout.tree.TreeNode
import com.pl.myworkoutapp.domain.model.workout.tree.WorkoutTreeNormalizer
import com.pl.myworkoutapp.domain.model.workout.tree.toTree
import com.pl.myworkoutapp.ui.common.UiText
import com.pl.myworkoutapp.ui.common.asUiText
import com.pl.myworkoutapp.ui.theme.*
import com.pl.myworkoutapp.ui.workouts.*

/**
 * Dokonuje przekształcenia, ale tylko dla ćwiczeń typu builtin (te nie wymagają dostępu do repo)
 */
fun transform(workout: Workout, metrics: WorkoutMetrics): WorkoutWithExercisesUiModel {
    val exerciseIds = workout.items.extractExerciseIds()
    val exercises = exerciseIds.map { id ->
        when (id) {
            is ExerciseId.BuiltIn -> BuiltInExerciseRegistry.get((id).id)
            is ExerciseId.Custom -> error("Custom not supported")
        }
    }.toSet()
    return transform(workout, metrics, exercises)
}

fun transform(
    workout: Workout,
    metrics: WorkoutMetrics,
    exercises: Set<Exercise>
): WorkoutWithExercisesUiModel {
    val exercisesMap = exercises.associateBy { it.id }
    val workoutUiModel = workout.toUi(metrics)

    val itemsUi = workout.items.toTree()
        .toUiItems { exerciseId, quantity ->
            exercisesMap.getValue(exerciseId).toUiBase(exerciseId, quantity)
        }
        .mapIndexed { idx, item ->
            when (item) {
                is CircuitUiItem -> item.copy(key = idx)
                is ExerciseUiItem -> item.copy(key = idx)
            }
        }

    return WorkoutWithExercisesUiModel(
        workout = workoutUiModel,
        items = itemsUi
    )
}

/**
 * Przelicza domenowe drzewo treningu na płaską listę modeli UI.
 *
 * @param exerciseUi dostarcza prezentację ćwiczenia (nazwa, obraz, ilość) dla
 * identyfikatora i ilości z węzła; warstwa domeny nie zna modeli UI.
 */
fun List<TreeNode>.toUiItems(
    normalizer: WorkoutTreeNormalizer = WorkoutTreeNormalizer(),
    exerciseUi: (ExerciseId, Quantity) -> ExerciseUiItem
): List<WorkoutUiItem> {
    return normalizer.normalize(this).map { flat ->
        when (val node = flat.node) {
            is ExerciseNode -> exerciseUi(node.exerciseId, node.quantity).copy(
                key = node.key,
                depth = flat.depth,
                timeline = flat.ancestorsIsLast.toTimeline(),
            )

            is CircuitNode -> CircuitUiItem(
                key = node.key,
                depth = flat.depth,
                timeline = flat.ancestorsIsLast.toTimeline(),
                phase = node.phase,
                structure = node.structure.toUi(),
                title = node.titleUiText(),
            )
        }
    }
}

/**
 * Buduje domenowe drzewo z płaskiej listy modeli UI na podstawie ich głębokości.
 */
fun List<WorkoutUiItem>.toDomainTree(): List<TreeNode> {
    val result = mutableListOf<TreeNode>()
    val stack = mutableListOf<CircuitNode>()

    forEach { uiItem ->
        require(uiItem.depth <= stack.size) {
            "Invalid hierarchy: depth=${uiItem.depth}, stack=${stack.size}"
        }

        while (stack.size > uiItem.depth) {
            val finished = stack.removeAt(stack.lastIndex)
            result.attach(stack, finished)
        }

        when (uiItem) {
            is ExerciseUiItem -> {
                result.attach(stack, uiItem.toNode(stack.lastOrNull()))
            }

            is CircuitUiItem -> {
                val node = uiItem.toNode(stack.lastOrNull())
                stack.add(node)
            }
        }
    }

    while (stack.isNotEmpty()) {
        val finished = stack.removeAt(stack.lastIndex)
        result.attach(stack, finished)
    }

    return result
}

private fun MutableList<TreeNode>.attach(
    stack: List<CircuitNode>,
    node: TreeNode
) {
    if (stack.isEmpty()) {
        add(node)
    } else {
        stack.last().children.add(node)
    }
}

fun ExerciseUiItem.toNode(parent: CircuitNode? = null) = ExerciseNode(
    parent = parent,
    key = key,
    exerciseId = exerciseId,
    quantity = Quantity(quantityType, quantityValue),
)

fun CircuitUiItem.toNode(parent: CircuitNode? = null) = CircuitNode(
    parent = parent,
    key = key,
    phase = phase,
    name = title.toCircuitNameOrNull(),
    structure = structure.toDomain(),
)

private fun CircuitNode.titleUiText(): UiText {
    val circuitName = name
    return if (!circuitName.isNullOrBlank()) circuitName.asUiText() else phase.asUiText()
}

fun UiText.toCircuitNameOrNull(): String? = when (this) {
    is UiText.DynamicString -> value.trim().ifBlank { null }
    UiText.Empty -> null
    is UiText.StringResourceId -> null
}

//na razie bardzo prosto
val treeColors = listOf(
    TrafficPurple,
    PearlOpalGreen,
    FernGreen,
    BrillantBlue,
)

fun List<Boolean>.toTimeline(): List<TimeLineItemType> {
    return this.mapIndexed { levelIndex, isLast ->
        val color = treeColors[levelIndex % treeColors.size]
        if (levelIndex == lastIndex) {
            if (isLast) TimeLineItemType.End(color)
            else TimeLineItemType.Triple(color)
        } else {
            if (isLast) TimeLineItemType.None() else TimeLineItemType.Vertical(color)
        }
    }
}
