package com.pl.myworkoutapp.domain.execution

import kotlin.time.Instant

/**
 * Wyznacza listę zdarzeń ([ExecutionEvent]) na podstawie przejścia ze starego stanu do nowego stanu
 * w odpowiedzi na komendę sterującą.
 *
 * Czysty przelicznik różnic w stanie runtime'u (np. wykrywanie ukończenia ćwiczenia lub przejścia do nowego kroku).
 */
class ExecutionEventResolver {
    fun resolve(
        old: WorkoutExecutionRuntime,
        new: WorkoutExecutionRuntime,
        command: ExecutionCommand,
        now: Instant,
    ): List<ExecutionEvent> {
        if (command is ExecutionCommand.Pause || command is ExecutionCommand.Resume) {
            return emptyList()
        }
        return buildList {
            val oldStepIndex = old.state.stepIndexOrNull()
            val newStepIndex = new.state.stepIndexOrNull()
            val oldExerciseState = old.state as? ExerciseState
            val newExerciseState = new.state as? ExerciseState
            oldExerciseState?.let { exerciseState ->
                val exerciseEnded =
                    oldStepIndex != newStepIndex ||
                        newExerciseState?.startTime != exerciseState.startTime
                if (exerciseEnded) {
                    val exeStep =
                        old.plan.steps.getOrNull(exerciseState.stepIndex) as? ExecutionStep.ExerciseStep
                    exeStep?.let {
                        val countdownCompletedByTick =
                            command == ExecutionCommand.Tick &&
                                exerciseState.targetState.let { target ->
                                    target is ExerciseTargetState.Countdown &&
                                        target.remainingSeconds <= 1
                                }
                        if (
                            command == ExecutionCommand.Skip ||
                            (!countdownCompletedByTick && exceededTimeLimit(old, exeStep, now))
                        ) {
                            add(
                                ExecutionEvent.ExerciseSkipped(
                                    sessionId = old.session.id,
                                    exercise = exeStep.exercise,
                                    quantity = exeStep.quantity,
                                    at = now,
                                    progress = new.calculateProgress(),
                                    weightKg = old.weightKg,
                                )
                            )
                        } else {
                            add(
                                ExecutionEvent.ExerciseCompleted(
                                    weightKg = old.weightKg,
                                    sessionId = old.session.id,
                                    exercise = exeStep.exercise,
                                    quantity = exeStep.quantity,
                                    startTime = exerciseState.startTime,
                                    endTime = now,
                                    progress = new.calculateProgress()
                                )
                            )
                        }
                    }
                }
            }
            if (newStepIndex != null && oldStepIndex != newStepIndex) {
                add(
                    ExecutionEvent.StepStarted(
                        sessionId = new.session.id,
                        stepIndex = newStepIndex
                    )
                )
            }
            if (new.state == FinishedState && old.state != FinishedState) {
                add(
                    ExecutionEvent.WorkoutFinished(
                        new.session.id,
                        now
                    )
                )
            }
        }
    }

    private fun exceededTimeLimit(
        runtime: WorkoutExecutionRuntime,
        step: ExecutionStep.ExerciseStep,
        now: Instant,
    ): Boolean {
        val state = runtime.state as? ExerciseState ?: return false
        val intervalExpired = step.intervalSeconds?.let {
            (now - state.startTime).inWholeSeconds >= it.toLong()
        } == true
        val loop = runtime.plan.amrapLoops.firstOrNull {
            state.stepIndex in it.startStepIndex..it.endStepIndex
        }
        val loopExpired = loop?.let { amrap ->
            runtime.amrapStartedAt[amrap.startStepIndex]?.let { startedAt ->
                (now - startedAt).inWholeSeconds >= amrap.durationSeconds.toLong()
            }
        } == true
        return intervalExpired || loopExpired
    }
}
