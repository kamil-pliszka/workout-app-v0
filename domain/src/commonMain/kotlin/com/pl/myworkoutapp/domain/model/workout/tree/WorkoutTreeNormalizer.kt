package com.pl.myworkoutapp.domain.model.workout.tree

/**
 * Węzeł drzewa przeliczony na płaską strukturę: z głębokością oraz listą
 * informacji, czy dany poziom nadrzędny zamyka rodzeństwo.
 */
data class FlatTreeNode(
    val node: TreeNode,
    val depth: Int,
    val ancestorsIsLast: List<Boolean>
)

/**
 * Wylicza płaską strukturę przejścia drzewa treningu (głębokość i kolejność)
 * bez żadnych elementów prezentacji.
 */
class WorkoutTreeNormalizer {

    fun normalize(tree: List<TreeNode>): List<FlatTreeNode> = tree.flatten()
}

private fun List<TreeNode>.flatten(): List<FlatTreeNode> {
    val result = mutableListOf<FlatTreeNode>()

    fun visit(
        node: TreeNode,
        depth: Int,
        isLast: Boolean,
        ancestors: List<Boolean>
    ) {
        result += FlatTreeNode(node, depth, ancestors + isLast)

        if (node is CircuitNode) {
            node.children.forEachIndexed { index, child ->
                val isChildLast = index == node.children.lastIndex
                val childAncestors = ancestors + isLast
                visit(child, depth + 1, isChildLast, childAncestors)
            }
        }
    }

    forEachIndexed { index, node ->
        val isLast = index == lastIndex
        visit(node, depth = 0, isLast = isLast, ancestors = emptyList())
    }
    return result
}
