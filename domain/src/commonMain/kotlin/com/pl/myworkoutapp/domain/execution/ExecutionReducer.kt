package com.pl.myworkoutapp.domain.execution

import kotlin.time.Instant

/**
 * Warstwa zgodności dla starszych wywołań akcji. Przejścia wykonuje wyłącznie
 * [ExecutionStateMachine].
 */
class ExecutionReducer(
    private val stateMachine: ExecutionStateMachine = ExecutionStateMachine(),
) {

    fun reduce(
        runtime: WorkoutExecutionRuntime,
        action: ExecutionAction,
        now: Instant,
    ): WorkoutExecutionRuntime = stateMachine.transition(
        runtime = runtime,
        command = when (action) {
            ExecutionAction.Tick -> ExecutionCommand.Tick
            ExecutionAction.Skip -> ExecutionCommand.Skip
            ExecutionAction.FinishExercise -> ExecutionCommand.FinishExercise
            ExecutionAction.Pause -> ExecutionCommand.Pause
            ExecutionAction.Resume -> ExecutionCommand.Resume
        },
        now = now,
    )
}
