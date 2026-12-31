package com.pl.myworkoutapp.domain.execution

/**
 * Plan wykonania treningu: uporządkowana lista kroków ([ExecutionStep])
 * zbudowana z modelu treningu przez [ExecutionPlanBuilder].
 */
data class ExecutionPlan(
    //val nodes: List<ExecutionNode> //TODO - docelowa wersja
    val steps: List<ExecutionStep>
)
