package com.pl.myworkoutapp.domain.execution

/**
 * Plan wykonania treningu: uporządkowana lista kroków ([ExecutionStep])
 * zbudowana z modelu treningu przez [ExecutionPlanBuilder].
 */
data class AmrapLoop(
    val startStepIndex: Int,
    val endStepIndex: Int,
    val durationSeconds: Int,
)

data class ExecutionPlan(
    val steps: List<ExecutionStep>,
    val amrapLoops: List<AmrapLoop> = emptyList(),
)
