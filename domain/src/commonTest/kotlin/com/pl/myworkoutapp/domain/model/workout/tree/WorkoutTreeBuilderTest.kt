package com.pl.myworkoutapp.domain.model.workout.tree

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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Testuje: flat -> tree
 * Czyli:
 *
 * root exercise
 * root circuit
 * nested exercise
 * nested circuit
 * mixed hierarchy
 */
class WorkoutTreeBuilderTest {

    private fun exercise(value: Int = 10) = WorkoutExercise(
        exerciseId = BuiltInExerciseId.PLANK.asExerciseId(),
        quantity = Quantity(QuantityType.REPS, value),
    )

    private fun circuit(vararg items: WorkoutItem) = Circuit(
        phase = Phase.MAIN,
        name = null,
        structure = CircuitStructure.Standard(1),
        items = items.toList(),
    )

    @Test
    fun builds_tree_from_root_exercise() {
        val tree = listOf(exercise()).toTree()

        assertEquals(1, tree.size)
        assertTrue(tree[0] is ExerciseNode)
        assertNull(tree[0].parent)
    }

    @Test
    fun builds_tree_from_circuit_with_nested_exercise() {
        val tree = listOf(circuit(exercise())).toTree()

        assertEquals(1, tree.size)
        assertNull(tree[0].parent)
        val circuit = tree[0] as CircuitNode

        assertEquals(1, circuit.children.size)
        val item = circuit.children[0]
        assertTrue(item is ExerciseNode)
        assertEquals(circuit, item.parent)
    }

    @Test
    fun builds_tree_from_mixed_hierarchy() {
        val tree = listOf(
            exercise(),
            circuit(
                exercise(),
                exercise(),
            ),
            exercise(),
        ).toTree()

        assertEquals(3, tree.size)
        assertTrue(tree[0] is ExerciseNode)
        assertTrue(tree[2] is ExerciseNode)

        val circuit = tree[1] as CircuitNode
        assertEquals(2, circuit.children.size)
        assertTrue(circuit.children.all { it.parent == circuit })
    }

    @Test
    fun builds_nested_circuits_tree() {
        val tree = listOf(
            exercise(),
            circuit(
                circuit(
                    circuit(exercise()),
                ),
            ),
        ).toTree()

        assertEquals(2, tree.size)
        assertTrue(tree[0] is ExerciseNode)

        val circuitOuter = tree[1] as CircuitNode
        assertEquals(1, circuitOuter.children.size)

        val circuitMiddle = circuitOuter.children[0] as CircuitNode
        assertEquals(1, circuitMiddle.children.size)
        assertEquals(circuitOuter, circuitMiddle.parent)

        val circuitInner = circuitMiddle.children[0] as CircuitNode
        assertEquals(1, circuitInner.children.size)

        val item = circuitInner.children[0]
        assertTrue(item is ExerciseNode)
        assertEquals(circuitInner, item.parent)
    }

    @Test
    fun builds_tree_keeping_workout_order_and_quantities() {
        val tree = listOf(
            circuit(exercise(value = 5)),
            exercise(value = 7),
        ).toTree()

        assertEquals(2, tree.size)
        val circuit = tree[0] as CircuitNode
        val nested = circuit.children[0] as ExerciseNode
        assertEquals(5, nested.quantity.value)
        assertEquals(7, (tree[1] as ExerciseNode).quantity.value)
    }
}
