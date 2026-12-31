package com.pl.myworkoutapp.domain.model.workout.tree

import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.exercise.asExerciseId
import com.pl.myworkoutapp.domain.model.workout.CircuitStructure
import com.pl.myworkoutapp.domain.model.workout.Phase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Testuje operacje na tree:
 *
 * insert before
 * insert after
 * insert inside
 * move subtree
 * move root -> inside circuit
 * move out of circuit
 * delete exercise
 * delete circuit
 * delete subtree
 * reject illegal moves
 *
 * To jest core logiki.
 */
class WorkoutTreeMutationTest {

    private val mutator = WorkoutTreeMutator()
    private val policy = WorkoutTreePolicy()

    private fun exerciseId(): ExerciseId = BuiltInExerciseId.PLANK.asExerciseId()

    private fun quantity(value: Int = 10) = Quantity(QuantityType.REPS, value)

    private fun exerciseNode(
        key: Int,
        parent: CircuitNode? = null,
        value: Int = 10,
    ) = ExerciseNode(
        parent = parent,
        key = key,
        exerciseId = exerciseId(),
        quantity = quantity(value),
    )

    private fun circuitNode(
        key: Int,
        parent: CircuitNode? = null,
        structure: CircuitStructure = CircuitStructure.Standard(2),
    ) = CircuitNode(
        parent = parent,
        key = key,
        phase = Phase.MAIN,
        name = null,
        structure = structure,
    )

    @Test
    fun insert_exercise_at_root_appends_node() {
        val tree = listOf<TreeNode>(exerciseNode(1))

        val result = mutator.apply(
            tree,
            WorkoutTreeMutation.InsertExercise(
                key = 2,
                exerciseId = exerciseId(),
                quantity = quantity(15),
                targetKey = null,
                position = DropPosition.BEFORE,
            )
        )

        assertEquals(listOf(1, 2), result.map { it.key })
        assertNull(result[1].parent)
        assertEquals(15, (result[1] as ExerciseNode).quantity.value)
    }

    @Test
    fun insert_exercise_inside_circuit_becomes_child() {
        val circuit = circuitNode(1)
        val tree = listOf<TreeNode>(circuit)

        val result = mutator.apply(
            tree,
            WorkoutTreeMutation.InsertExercise(
                key = 2,
                exerciseId = exerciseId(),
                quantity = quantity(),
                targetKey = 1,
                position = DropPosition.INSIDE,
            )
        )

        assertEquals(1, result.size)
        val resultCircuit = result[0] as CircuitNode
        assertEquals(listOf(2), resultCircuit.children.map { it.key })
        assertSame(resultCircuit, resultCircuit.children[0].parent)
    }

    @Test
    fun insert_exercise_before_sibling_keeps_order() {
        val tree = listOf<TreeNode>(exerciseNode(1), exerciseNode(2))

        val result = mutator.apply(
            tree,
            WorkoutTreeMutation.InsertExercise(
                key = 3,
                exerciseId = exerciseId(),
                quantity = quantity(),
                targetKey = 2,
                position = DropPosition.BEFORE,
            )
        )

        assertEquals(listOf(1, 3, 2), result.map { it.key })
    }

    @Test
    fun insert_circuit_before_target_at_root() {
        val tree = listOf<TreeNode>(exerciseNode(1))

        val result = mutator.apply(
            tree,
            WorkoutTreeMutation.InsertCircuit(
                key = 2,
                phase = Phase.MAIN,
                name = "Core",
                structure = CircuitStructure.Standard(1),
                targetKey = 1,
                position = DropPosition.BEFORE,
            )
        )

        assertEquals(listOf(2, 1), result.map { it.key })
        val circuit = result[0] as CircuitNode
        assertEquals("Core", circuit.name)
        assertEquals(CircuitStructure.Standard(1), circuit.structure)
    }

    @Test
    fun move_exercise_into_circuit() {
        val circuit = circuitNode(1)
        val tree = listOf<TreeNode>(exerciseNode(2), circuit)

        val result = mutator.apply(
            tree,
            WorkoutTreeMutation.Move(
                draggedKey = 2,
                targetKey = 1,
                position = DropPosition.INSIDE,
            )
        )

        assertEquals(listOf(1), result.map { it.key })
        val resultCircuit = result[0] as CircuitNode
        assertEquals(listOf(2), resultCircuit.children.map { it.key })
        assertSame(resultCircuit, resultCircuit.children[0].parent)
    }

    @Test
    fun move_exercise_out_of_circuit_after_root_sibling() {
        val circuit = circuitNode(1)
        val nested = exerciseNode(2, parent = circuit)
        circuit.children.add(nested)
        val tree = listOf<TreeNode>(circuit, exerciseNode(3))

        val result = mutator.apply(
            tree,
            WorkoutTreeMutation.Move(
                draggedKey = 2,
                targetKey = 3,
                position = DropPosition.AFTER,
            )
        )

        assertEquals(listOf(1, 3, 2), result.map { it.key })
        assertTrue((result[0] as CircuitNode).children.isEmpty())
        assertNull(result[2].parent)
    }

    @Test
    fun delete_circuit_removes_subtree() {
        val circuit = circuitNode(1)
        circuit.children.add(exerciseNode(2, parent = circuit))
        val tree = listOf<TreeNode>(circuit, exerciseNode(3))

        val result = mutator.apply(tree, WorkoutTreeMutation.Delete(key = 1))

        assertEquals(listOf(3), result.map { it.key })
    }

    @Test
    fun delete_nested_exercise_removes_it_from_circuit() {
        val circuit = circuitNode(1)
        circuit.children.add(exerciseNode(2, parent = circuit))
        circuit.children.add(exerciseNode(3, parent = circuit))
        val tree = listOf<TreeNode>(circuit)

        val result = mutator.apply(tree, WorkoutTreeMutation.Delete(key = 2))

        assertEquals(listOf(3), (result[0] as CircuitNode).children.map { it.key })
    }

    @Test
    fun replace_exercise_keeps_key_and_position() {
        val circuit = circuitNode(1)
        circuit.children.add(exerciseNode(2, parent = circuit))
        val tree = listOf<TreeNode>(circuit)

        val result = mutator.apply(
            tree,
            WorkoutTreeMutation.ReplaceExercise(
                key = 2,
                exerciseId = BuiltInExerciseId.SQUATS.asExerciseId(),
                quantity = quantity(20),
            )
        )

        val replaced = (result[0] as CircuitNode).children[0] as ExerciseNode
        assertEquals(2, replaced.key)
        assertEquals(BuiltInExerciseId.SQUATS.asExerciseId(), replaced.exerciseId)
        assertEquals(20, replaced.quantity.value)
        assertSame(result[0] as CircuitNode, replaced.parent)
    }

    @Test
    fun policy_rejects_move_into_itself() {
        val tree = listOf<TreeNode>(circuitNode(1))

        val allowed = policy.canApply(
            tree,
            WorkoutTreeMutation.Move(
                draggedKey = 1,
                targetKey = 1,
                position = DropPosition.INSIDE,
            )
        )

        assertFalse(allowed)
    }

    @Test
    fun policy_rejects_move_into_descendant() {
        val outer = circuitNode(1)
        val inner = circuitNode(2, parent = outer)
        outer.children.add(inner)
        val tree = listOf<TreeNode>(outer)

        val allowed = policy.canApply(
            tree,
            WorkoutTreeMutation.Move(
                draggedKey = 1,
                targetKey = 2,
                position = DropPosition.INSIDE,
            )
        )

        assertFalse(allowed)
    }

    @Test
    fun policy_rejects_move_circuit_into_tabata_circuit() {
        val tabata = circuitNode(1, structure = CircuitStructure.Tabata(rounds = 8, workSec = 20, restSec = 10))
        val tree = listOf<TreeNode>(tabata, circuitNode(2))

        val allowed = policy.canApply(
            tree,
            WorkoutTreeMutation.Move(
                draggedKey = 2,
                targetKey = 1,
                position = DropPosition.INSIDE,
            )
        )

        assertFalse(allowed)
    }

    @Test
    fun policy_allows_move_exercise_into_tabata_circuit() {
        val tabata = circuitNode(1, structure = CircuitStructure.Tabata(rounds = 8, workSec = 20, restSec = 10))
        val tree = listOf<TreeNode>(tabata, exerciseNode(2))

        val allowed = policy.canApply(
            tree,
            WorkoutTreeMutation.Move(
                draggedKey = 2,
                targetKey = 1,
                position = DropPosition.INSIDE,
            )
        )

        assertTrue(allowed)
    }

    @Test
    fun policy_rejects_replace_of_missing_node() {
        val tree = listOf<TreeNode>(exerciseNode(1))

        val allowed = policy.canApply(
            tree,
            WorkoutTreeMutation.ReplaceExercise(
                key = 99,
                exerciseId = exerciseId(),
                quantity = quantity(),
            )
        )

        assertFalse(allowed)
    }
}
