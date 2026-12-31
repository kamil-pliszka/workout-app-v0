package com.pl.myworkoutapp.ui.common

import com.pl.myworkoutapp.domain.model.workout.tree.DropPosition

data class DragDropEvent(
    val draggedKey: Int,
    val targetKey: Int,
    val position: DropPosition
)