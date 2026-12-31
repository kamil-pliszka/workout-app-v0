package com.pl.myworkoutapp.data.mappers

import com.pl.myworkoutapp.data.database.CustomWorkoutItemEntity
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.exercise.asExerciseId
import com.pl.myworkoutapp.domain.model.workout.Circuit
import com.pl.myworkoutapp.domain.model.workout.CircuitStructure
import com.pl.myworkoutapp.domain.model.workout.Phase
import com.pl.myworkoutapp.domain.model.workout.WorkoutExercise
import com.pl.myworkoutapp.domain.model.workout.WorkoutItem
import kotlin.test.Test
import kotlin.test.assertEquals

class WorkoutTreePersistenceMapperTest {
    private val items = listOf(
        WorkoutExercise(
            BuiltInExerciseId.PUSH_UP.asExerciseId(),
            Quantity(QuantityType.REPS, 10),
        ),
        Circuit(
            phase = Phase.MAIN,
            name = "Main",
            structure = CircuitStructure.Standard(rounds = 2),
            items = listOf(
                WorkoutExercise(
                    BuiltInExerciseId.SQUATS.asExerciseId(),
                    Quantity(QuantityType.REPS, 12),
                ),
                Circuit(
                    phase = Phase.COOLDOWN,
                    structure = CircuitStructure.Tabata(rounds = 3, workSec = 20, restSec = 10),
                    items = listOf(
                        WorkoutExercise(
                            BuiltInExerciseId.PLANK.asExerciseId(),
                            Quantity(QuantityType.DURATION, 30),
                        ),
                    ),
                ),
            ),
        ),
    )

    @Test
    fun flatten_preservesDepthFirstOrderAndParentIndices() {
        val flatItems = WorkoutFlatteningMapper().flatten(items)

        assertEquals(listOf(null, null, 1, 1, 3), flatItems.map { it.parentIndex })
        assertEquals(listOf(0, 1, 0, 1, 0), flatItems.map { it.position })
        assertEquals(
            listOf("EXERCISE", "CIRCUIT", "EXERCISE", "CIRCUIT", "EXERCISE"),
            flatItems.map { it.itemEntity.type },
        )
    }

    @Test
    fun treeBuilder_reconstructsNestedItemsFromFlatRows() {
        val flatItems = WorkoutFlatteningMapper().flatten(items)
        val ids = flatItems.indices.map { it.toLong() + 1L }
        val rows = flatItems.mapIndexed { index, item ->
            item.itemEntity.copy(
                id = ids[index],
                workoutId = 7L,
                parentId = item.parentIndex?.let(ids::get),
            )
        }

        assertEquals(items, WorkoutEntityTreeBuilder().build(rows))
    }

    @Test
    fun treeBuilder_preservesSiblingOrderFromSortedRows() {
        val rows = listOf(
            exerciseEntity(id = 1, parentId = null, position = 0, exercise = "SQUATS"),
            exerciseEntity(id = 2, parentId = null, position = 1, exercise = "PUSH_UP"),
        )

        val result = WorkoutEntityTreeBuilder().build(rows)

        assertEquals(
            listOf(
                BuiltInExerciseId.SQUATS.asExerciseId(),
                BuiltInExerciseId.PUSH_UP.asExerciseId(),
            ),
            result.map { (it as WorkoutExercise).exerciseId },
        )
    }

    private fun exerciseEntity(
        id: Long,
        parentId: Long?,
        position: Int,
        exercise: String,
    ) = CustomWorkoutItemEntity(
        id = id,
        workoutId = 1,
        parentId = parentId,
        position = position,
        type = "EXERCISE",
        builtInExerciseId = exercise,
        customExerciseId = null,
        quantityValue = 1,
        quantityType = "REPS",
        phase = null,
        name = null,
        structureType = null,
        structureData = null,
    )
}
