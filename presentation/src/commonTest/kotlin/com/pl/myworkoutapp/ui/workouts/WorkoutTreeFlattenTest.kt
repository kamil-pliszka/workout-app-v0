package com.pl.myworkoutapp.ui.workouts

import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.exercise.asExerciseId
import com.pl.myworkoutapp.domain.model.workout.CircuitStructure
import com.pl.myworkoutapp.domain.model.workout.Phase
import com.pl.myworkoutapp.domain.model.workout.tree.CircuitNode
import com.pl.myworkoutapp.domain.model.workout.tree.ExerciseNode
import com.pl.myworkoutapp.domain.model.workout.tree.TreeNode
import com.pl.myworkoutapp.domain.model.workout.tree.WorkoutTreeNormalizer
import com.pl.myworkoutapp.ui.workouts.tree.toTimeline
import com.pl.myworkoutapp.ui.workouts.tree.treeColors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Testuje:
 * tree -> flat
 *
 * Czyli:
 *
 * poprawny depth
 * poprawny parentKey
 * poprawny order
 * poprawny timeline
 */
class WorkoutTreeFlattenTest {

    private val exerciseId = BuiltInExerciseId.PLANK.asExerciseId()

    private val normalizer = WorkoutTreeNormalizer()

    private fun exerciseNode(key: Int, parent: CircuitNode? = null) = ExerciseNode(
        parent = parent,
        key = key,
        exerciseId = exerciseId,
        quantity = Quantity(QuantityType.REPS, 10),
    )

    private fun circuitNode(key: Int, vararg children: TreeNode): CircuitNode {
        val node = CircuitNode(
            parent = null,
            key = key,
            phase = Phase.MAIN,
            name = "CIRC:$key",
            structure = CircuitStructure.Standard(2),
        )
        children.forEach { child ->
            child.parent = node
            node.children += child
        }
        return node
    }

    /**
     * Drzewo:
     * exercise(1), circuit(2) -> [exercise(3), circuit(4) -> [exercise(5)]], exercise(6).
     */
    private fun sampleTree(): List<TreeNode> = listOf(
        exerciseNode(key = 1),
        circuitNode(2, exerciseNode(key = 3), circuitNode(4, exerciseNode(key = 5))),
        exerciseNode(key = 6),
    )

    @Test
    fun normalize_keeps_tree_order() {
        val flat = normalizer.normalize(sampleTree())

        assertEquals(listOf(1, 2, 3, 4, 5, 6), flat.map { it.node.key })
    }

    @Test
    fun normalize_computes_depth() {
        val flat = normalizer.normalize(sampleTree())

        assertEquals(listOf(0, 0, 1, 1, 2, 0), flat.map { it.depth })
    }

    @Test
    fun normalize_exposes_parent_key() {
        val flat = normalizer.normalize(sampleTree())

        assertEquals(
            listOf(null, null, 2, 2, 4, null),
            flat.map { it.node.parent?.key },
        )
    }

    @Test
    fun normalize_marks_ancestors_is_last() {
        val flat = normalizer.normalize(sampleTree())

        assertEquals(
            listOf(
                listOf(false),
                listOf(false),
                listOf(false, false),
                listOf(false, true),
                listOf(false, true, true),
                listOf(true),
            ),
            flat.map { it.ancestorsIsLast },
        )
    }

    @Test
    fun normalize_ancestors_has_one_entry_per_level() {
        val flat = normalizer.normalize(sampleTree())

        assertTrue(flat.all { it.ancestorsIsLast.size == it.depth + 1 })
    }

    @Test
    fun normalize_ancestors_map_to_timeline() {
        val flat = normalizer.normalize(sampleTree())

        // circuit(2) - jedyny korzeń poza ostatnim, więc tylko wskaźnik w prawo
        assertEquals(
            listOf<TimeLineItemType>(TimeLineItemType.Triple(treeColors[0])),
            flat[1].ancestorsIsLast.toTimeline(),
        )
        // exercise(3) - pierwsze z dwojga dzieci circuit(2)
        assertEquals(
            listOf(
                TimeLineItemType.Vertical(treeColors[0]),
                TimeLineItemType.Triple(treeColors[1]),
            ),
            flat[2].ancestorsIsLast.toTimeline(),
        )
        // circuit(4) - ostatnie dziecko circuit(2), zamyka poziom
        assertEquals(
            listOf(
                TimeLineItemType.Vertical(treeColors[0]),
                TimeLineItemType.End(treeColors[1]),
            ),
            flat[3].ancestorsIsLast.toTimeline(),
        )
        // exercise(5) - ostatnie dziecko circuit(4), więc linia na jego poziomie się kończy
        assertEquals(
            listOf(
                TimeLineItemType.Vertical(treeColors[0]),
                TimeLineItemType.None(),
                TimeLineItemType.End(treeColors[2]),
            ),
            flat[4].ancestorsIsLast.toTimeline(),
        )
        // exercise(6) - ostatni korzeń
        assertEquals(
            listOf<TimeLineItemType>(TimeLineItemType.End(treeColors[0])),
            flat[5].ancestorsIsLast.toTimeline(),
        )
    }

    @Test
    fun normalize_returns_empty_list_for_empty_tree() {
        assertTrue(normalizer.normalize(emptyList()).isEmpty())
    }

    @Test
    fun normalize_single_root_is_timeline_end() {
        val single = normalizer.normalize(listOf<TreeNode>(exerciseNode(key = 1))).single()

        assertEquals(0, single.depth)
        assertEquals(listOf(true), single.ancestorsIsLast)
        assertEquals(
            listOf<TimeLineItemType>(TimeLineItemType.End(treeColors[0])),
            single.ancestorsIsLast.toTimeline(),
        )
    }

    @Test
    fun normalize_circuit_without_children_gives_single_entry() {
        val flat = normalizer.normalize(listOf<TreeNode>(circuitNode(key = 1)))

        val single = flat.single()
        assertTrue(single.node is CircuitNode)
        val circuit = single.node as CircuitNode
        assertEquals(0, single.depth)
        assertEquals(listOf(true), single.ancestorsIsLast)
        assertTrue(circuit.children.isEmpty())
    }

    @Test
    fun normalize_reuses_node_instances() {
        val tree = sampleTree()

        val flat = normalizer.normalize(tree)

        assertEquals(6, flat.size)
        assertSame(tree[0], flat[0].node)
        assertSame(tree[1], flat[1].node)
        assertSame(tree[2], flat[5].node)
    }
}