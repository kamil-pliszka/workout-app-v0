package com.pl.myworkoutapp.ui.workouts.tree

import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.exercise.asExerciseId
import com.pl.myworkoutapp.domain.model.workout.CircuitStructure
import com.pl.myworkoutapp.domain.model.workout.Phase
import com.pl.myworkoutapp.domain.model.workout.tree.CircuitNode
import com.pl.myworkoutapp.domain.model.workout.tree.ExerciseNode
import com.pl.myworkoutapp.domain.model.workout.tree.TreeNode
import com.pl.myworkoutapp.ui.common.EmptyUiText
import com.pl.myworkoutapp.ui.common.UiImage
import com.pl.myworkoutapp.ui.common.asUiText
import com.pl.myworkoutapp.ui.workouts.CircuitUiItem
import com.pl.myworkoutapp.ui.workouts.ExerciseUiItem
import com.pl.myworkoutapp.ui.workouts.TimeLineItemType
import com.pl.myworkoutapp.ui.workouts.asUiText
import com.pl.myworkoutapp.ui.workouts.circuit
import com.pl.myworkoutapp.ui.workouts.exercise
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WorkoutTreeUiMapperTest {

    private val exerciseId = BuiltInExerciseId.PLANK.asExerciseId()

    private fun exerciseUi(quantity: Quantity) = ExerciseUiItem(
        exerciseId = exerciseId,
        quantityType = quantity.type,
        quantityValue = quantity.value,
        name = "PLANK".asUiText(),
        image = UiImage.Empty,
    )

    @Test
    fun toUiItems_computes_depth_keys_and_timeline() {
        val circuit = CircuitNode(
            parent = null,
            key = 1,
            phase = Phase.MAIN,
            name = "Core",
            structure = CircuitStructure.Standard(2),
        )
        circuit.children += ExerciseNode(
            parent = circuit,
            key = 2,
            exerciseId = exerciseId,
            quantity = Quantity(QuantityType.REPS, 10),
        )
        circuit.children += ExerciseNode(
            parent = circuit,
            key = 3,
            exerciseId = exerciseId,
            quantity = Quantity(QuantityType.DURATION, 30),
        )
        val rootExercise = ExerciseNode(
            parent = null,
            key = 4,
            exerciseId = exerciseId,
            quantity = Quantity(QuantityType.REPS, 12),
        )

        val items = listOf<TreeNode>(circuit, rootExercise).toUiItems { _, quantity ->
            exerciseUi(quantity)
        }

        assertEquals(4, items.size)
        assertEquals(listOf(0, 1, 1, 0), items.map { it.depth })
        assertEquals(listOf(1, 2, 3, 4), items.map { it.key })

        val circuitUi = items[0] as CircuitUiItem
        assertEquals("Core".asUiText(), circuitUi.title)
        assertEquals(
            listOf<TimeLineItemType>(TimeLineItemType.Triple(treeColors[0])),
            circuitUi.timeline
        )

        val nestedFirst = items[1] as ExerciseUiItem
        assertEquals(10, nestedFirst.quantityValue)
        assertEquals(QuantityType.REPS, nestedFirst.quantityType)
        assertEquals(
            listOf<TimeLineItemType>(
                TimeLineItemType.Vertical(treeColors[0]),
                TimeLineItemType.Triple(treeColors[1]),
            ),
            nestedFirst.timeline
        )

        val nestedLast = items[2] as ExerciseUiItem
        assertEquals(
            listOf<TimeLineItemType>(
                TimeLineItemType.Vertical(treeColors[0]),
                TimeLineItemType.End(treeColors[1]),
            ),
            nestedLast.timeline
        )

        val rootUi = items[3] as ExerciseUiItem
        assertEquals(
            listOf<TimeLineItemType>(TimeLineItemType.End(treeColors[0])),
            rootUi.timeline
        )
    }

    @Test
    fun toUiItems_uses_phase_title_when_circuit_name_missing() {
        val circuit = CircuitNode(
            parent = null,
            key = 1,
            phase = Phase.WARMUP,
            name = null,
            structure = CircuitStructure.Standard(1),
        )

        val items = listOf<TreeNode>(circuit).toUiItems { _, quantity -> exerciseUi(quantity) }

        val circuitUi = items.single() as CircuitUiItem
        assertEquals(Phase.WARMUP.asUiText(), circuitUi.title)
    }

    @Test
    fun toDomainTree_builds_hierarchy_from_depth() {
        val items = listOf(
            exercise(key = 1, depth = 0),
            circuit(key = 2, depth = 0),
            exercise(key = 3, depth = 1),
            exercise(key = 4, depth = 1),
            exercise(key = 5, depth = 0),
        )

        val tree = items.toDomainTree()

        assertEquals(listOf(1, 2, 5), tree.map { it.key })

        val circuitNode = tree[1] as CircuitNode
        assertEquals("CIRC:2", circuitNode.name)
        assertEquals(CircuitStructure.Standard(2), circuitNode.structure)
        assertEquals(listOf(3, 4), circuitNode.children.map { it.key })
        assertTrue(circuitNode.children.all { it.parent == circuitNode })

        val rootExercise = tree[0] as ExerciseNode
        assertEquals(Quantity(QuantityType.REPS, 1), rootExercise.quantity)
        assertEquals(exercise(key = 1, depth = 0).exerciseId, rootExercise.exerciseId)
    }

    @Test
    fun circuitName_drops_blank_dynamic_and_resource_text() {
        assertNull("   ".asUiText().toCircuitNameOrNull())
        assertNull(EmptyUiText.toCircuitNameOrNull())
        assertNull(Phase.MAIN.asUiText().toCircuitNameOrNull())
        assertEquals("Core", "  Core  ".asUiText().toCircuitNameOrNull())
    }
}
