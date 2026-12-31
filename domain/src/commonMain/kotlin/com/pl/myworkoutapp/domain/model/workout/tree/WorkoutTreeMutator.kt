package com.pl.myworkoutapp.domain.model.workout.tree

/**
 * Czysty silnik mutacji drzewa treningu.
 *
 * Działa wyłącznie na `List<TreeNode>` i nie zna warstwy prezentacji ani
 * zdarzeń przeciągania. Zwraca zmodyfikowane drzewo.
 */
class WorkoutTreeMutator {

    fun apply(
        tree: List<TreeNode>,
        mutation: WorkoutTreeMutation
    ): List<TreeNode> {
        val roots = tree.toMutableList()

        return when (mutation) {
            is WorkoutTreeMutation.Move ->
                move(roots, mutation)

            is WorkoutTreeMutation.InsertExercise ->
                insertExercise(roots, mutation)

            is WorkoutTreeMutation.InsertCircuit ->
                insertCircuit(roots, mutation)

            is WorkoutTreeMutation.Delete ->
                delete(roots, mutation)

            is WorkoutTreeMutation.ReplaceExercise ->
                replaceExercise(roots, mutation)
        }
    }

    private fun move(
        roots: MutableList<TreeNode>,
        mutation: WorkoutTreeMutation.Move
    ): List<TreeNode> {
        val source = roots.findNode(mutation.draggedKey) ?: return roots
        val target = roots.findNode(mutation.targetKey) ?: return roots

        detach(roots, source)
        insert(roots, source, target, mutation.position)

        return roots
    }

    private fun insertExercise(
        roots: MutableList<TreeNode>,
        mutation: WorkoutTreeMutation.InsertExercise
    ): List<TreeNode> {
        val node = ExerciseNode(
            parent = null,
            key = mutation.key,
            exerciseId = mutation.exerciseId,
            quantity = mutation.quantity,
        )

        val targetKey = mutation.targetKey
        if (targetKey == null) {
            roots.add(node)
            return roots
        }

        val target = roots.findNode(targetKey) ?: return roots
        insert(roots, node, target, mutation.position)

        return roots
    }

    private fun insertCircuit(
        roots: MutableList<TreeNode>,
        mutation: WorkoutTreeMutation.InsertCircuit
    ): List<TreeNode> {
        val node = CircuitNode(
            parent = null,
            key = mutation.key,
            phase = mutation.phase,
            name = mutation.name,
            structure = mutation.structure,
        )

        val targetKey = mutation.targetKey
        if (targetKey == null) {
            roots.add(node)
            return roots
        }

        val target = roots.findNode(targetKey) ?: return roots
        insert(roots, node, target, mutation.position)

        return roots
    }

    private fun delete(
        roots: MutableList<TreeNode>,
        mutation: WorkoutTreeMutation.Delete
    ): List<TreeNode> {
        val node = roots.findNode(mutation.key) ?: return roots
        detach(roots, node)
        return roots
    }

    private fun replaceExercise(
        roots: MutableList<TreeNode>,
        mutation: WorkoutTreeMutation.ReplaceExercise
    ): List<TreeNode> {
        val current = roots.findNode(mutation.key) as? ExerciseNode ?: return roots
        val replacement = ExerciseNode(
            parent = current.parent,
            key = current.key,
            exerciseId = mutation.exerciseId,
            quantity = mutation.quantity,
        )

        replaceInParent(roots, current, replacement)
        return roots
    }

    private fun detach(
        roots: MutableList<TreeNode>,
        node: TreeNode
    ) {
        val parent = node.parent
        if (parent == null) {
            roots.remove(node)
        } else {
            parent.children.remove(node)
        }
    }

    private fun insert(
        roots: MutableList<TreeNode>,
        source: TreeNode,
        target: TreeNode,
        position: DropPosition
    ) {
        when (position) {
            DropPosition.BEFORE -> insertBefore(roots, source, target)
            DropPosition.AFTER -> insertAfter(roots, source, target)
            DropPosition.INSIDE -> insertInside(source, target)
        }
    }

    private fun insertBefore(
        roots: MutableList<TreeNode>,
        source: TreeNode,
        target: TreeNode
    ) {
        val parent = target.parent
        source.parent = parent

        val siblings = parent?.children ?: roots
        val index = siblings.indexOf(target)
        siblings.add(index, source)
    }

    private fun insertAfter(
        roots: MutableList<TreeNode>,
        source: TreeNode,
        target: TreeNode
    ) {
        val parent = target.parent
        source.parent = parent

        val siblings = parent?.children ?: roots
        val index = siblings.indexOf(target)
        siblings.add(index + 1, source)
    }

    private fun insertInside(
        source: TreeNode,
        target: TreeNode
    ) {
        val circuit = target as CircuitNode
        source.parent = circuit
        circuit.children.add(source)
    }

    private fun replaceInParent(
        roots: MutableList<TreeNode>,
        current: TreeNode,
        replacement: TreeNode
    ) {
        val parent = current.parent

        if (parent == null) {
            val index = roots.indexOf(current)
            roots[index] = replacement
        } else {
            val index = parent.children.indexOf(current)
            parent.children[index] = replacement
        }
    }
}
