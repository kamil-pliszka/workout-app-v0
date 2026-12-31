package com.pl.myworkoutapp.domain.model.workout.tree

import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.workout.CircuitStructure
import com.pl.myworkoutapp.domain.model.workout.Phase

/**
 * Węzeł drzewa treningu w warstwie domeny.
 *
 * Drzewo opisuje hierarchię pozycji treningu (ćwiczenia i obwody) niezależnie od
 * sposobu prezentacji. Klucz [key] jest lokalny dla konkretnego drzewa i służy
 * wyłącznie do adresowania węzłów w mutacjach.
 */
sealed class TreeNode {
    abstract var parent: CircuitNode?
    abstract val key: Int
}

class ExerciseNode(
    override var parent: CircuitNode?,
    override val key: Int = 0,
    val exerciseId: ExerciseId,
    val quantity: Quantity,
) : TreeNode()

class CircuitNode(
    override var parent: CircuitNode?,
    override val key: Int = 0,
    val phase: Phase,
    val name: String?,
    val structure: CircuitStructure,
    //mutable - bo nie chce dodawać pośredniegu buildera, to klasa wewnętrzna
    val children: MutableList<TreeNode> = mutableListOf()
) : TreeNode()

fun List<TreeNode>.findNode(key: Int): TreeNode? {
    for (node in this) {
        if (node.key == key) return node

        if (node is CircuitNode) {
            val found = node.children.findNode(key)
            if (found != null) return found
        }
    }
    return null
}

fun TreeNode.isDescendantOf(ancestorKey: Int): Boolean {
    var current = parent
    while (current != null) {
        if (current.key == ancestorKey) return true
        current = current.parent
    }
    return false
}
