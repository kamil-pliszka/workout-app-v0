package com.pl.myworkoutapp.domain.model.workout.tree

import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.exercise.asExerciseId
import com.pl.myworkoutapp.domain.model.workout.Circuit
import com.pl.myworkoutapp.domain.model.workout.CircuitStructure
import com.pl.myworkoutapp.domain.model.workout.Phase
import com.pl.myworkoutapp.domain.model.workout.WorkoutExercise
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WorkoutTreeDomainMapperTest {

    private val exerciseId = BuiltInExerciseId.PLANK.asExerciseId()

    @Test
    fun circuitNode_preservesName() {
        val node = CircuitNode(
            parent = null,
            key = 1,
            phase = Phase.MAIN,
            name = "Core finisher",
            structure = CircuitStructure.Standard(3),
        )

        val result = node.toDomain() as Circuit

        assertEquals("Core finisher", result.name)
        assertEquals(Phase.MAIN, result.phase)
        assertEquals(CircuitStructure.Standard(3), result.structure)
    }

    @Test
    fun circuitNode_mapsNullNameToNull() {
        val node = CircuitNode(
            parent = null,
            key = 1,
            phase = Phase.MAIN,
            name = null,
            structure = CircuitStructure.Standard(2),
        )

        val result = node.toDomain() as Circuit

        assertNull(result.name)
    }

    @Test
    fun circuitNode_mapsEmptyNameToEmptyString() {
        val node = CircuitNode(
            parent = null,
            key = 1,
            phase = Phase.WARMUP,
            name = "",
            structure = CircuitStructure.Standard(1),
        )

        val result = node.toDomain() as Circuit

        assertEquals("", result.name)
    }

    @Test
    fun roundTrip_preservesNamedAndUnnamedNestedCircuits() {
        val original = listOf(
            Circuit(
                phase = Phase.WARMUP,
                name = null,
                structure = CircuitStructure.Standard(1),
                items = listOf(
                    WorkoutExercise(exerciseId, Quantity(QuantityType.DURATION, 30)),
                ),
            ),
            Circuit(
                phase = Phase.MAIN,
                name = "Super set",
                structure = CircuitStructure.Standard(2),
                items = listOf(
                    Circuit(
                        phase = Phase.MAIN,
                        name = "Core",
                        structure = CircuitStructure.Standard(3),
                        items = listOf(
                            WorkoutExercise(exerciseId, Quantity(QuantityType.DURATION, 45)),
                        ),
                    ),
                ),
            ),
        )

        val roundTripped = original.toTree().toDomain()

        assertEquals(original, roundTripped)
    }

    @Test
    fun roundTrip_preservesExerciseQuantity() {
        val original = listOf(
            WorkoutExercise(exerciseId, Quantity(QuantityType.REPS_PER_SIDE, 12)),
        )

        val roundTripped = original.toTree().toDomain()

        assertEquals(original, roundTripped)
    }
}
