package com.pl.myworkoutapp.domain.execution

import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Automat stanów sesji treningowej. Wszystkie przejścia otrzymują chwilę
 * z zewnątrz, dzięki czemu logika pozostaje deterministyczna.
 */
class ExecutionStateMachine {

    fun transition(
        runtime: WorkoutExecutionRuntime,
        command: ExecutionCommand,
        now: Instant,
    ): WorkoutExecutionRuntime {
        val next = when (command) {
            ExecutionCommand.Tick -> onTick(runtime, now)
            ExecutionCommand.Skip -> onSkip(runtime, now)
            ExecutionCommand.FinishExercise -> onFinishExercise(runtime, now)
            ExecutionCommand.Pause -> onPause(runtime, now)
            ExecutionCommand.Resume -> onResume(runtime, now)
        }
        return next.copy(
            progress = maxOf(
                runtime.progress,
                next.calculateProgress(),
                completedExerciseProgress(runtime, next),
            )
        )
    }

    private fun completedExerciseProgress(
        previous: WorkoutExecutionRuntime,
        next: WorkoutExecutionRuntime,
    ): Float {
        val previousExercise = previous.state as? ExerciseState ?: return 0f
        val nextExercise = next.state as? ExerciseState
        val exerciseEnded = nextExercise == null ||
            previousExercise.stepIndex != nextExercise.stepIndex ||
            previousExercise.startTime != nextExercise.startTime
        if (!exerciseEnded) return 0f

        val exerciseCount = previous.plan.steps.count { it is ExecutionStep.ExerciseStep }
        if (exerciseCount == 0) return 0f
        val completedExercises = previous.plan.steps.countIndexedBefore(previousExercise.stepIndex + 1) {
            it is ExecutionStep.ExerciseStep
        }
        return completedExercises.toFloat() / exerciseCount
    }

    private fun onTick(
        runtime: WorkoutExecutionRuntime,
        now: Instant,
    ): WorkoutExecutionRuntime {
        val active = runtime.state as? RunningState ?: return runtime
        val stepIndex = active.stepIndexOrNull()
        val countdownCompletesOnTick =
            (active as? ExerciseState)?.targetState.let { target ->
                target is ExerciseTargetState.Countdown && target.remainingSeconds <= 1
            }
        if (stepIndex != null && !countdownCompletesOnTick) {
            expiredAmrapAt(runtime, stepIndex, now)?.let { loop ->
                return exitAmrap(runtime, loop, now)
            }
        }

        return when (val state = active) {
            is EntryState -> {
                if (state.remainingSeconds <= 1) {
                    startWorkout(runtime, state.startStepIndex, now)
                } else {
                    runtime.copy(state = state.copy(remainingSeconds = state.remainingSeconds - 1))
                }
            }
            is ExerciseState -> {
                val step = runtime.plan.steps.getOrNull(state.stepIndex) as? ExecutionStep.ExerciseStep
                    ?: return runtime
                when (val target = state.targetState) {
                    is ExerciseTargetState.Countdown -> {
                        if (
                            target.remainingSeconds <= 1 ||
                            step.intervalSeconds?.let { hasElapsed(state.startTime, it, now) } == true
                        ) {
                            moveNext(runtime, now)
                        } else {
                            runtime.copy(
                                state = state.copy(
                                    targetState = target.copy(
                                        remainingSeconds = target.remainingSeconds - 1
                                    )
                                )
                            )
                        }
                    }
                    is ExerciseTargetState.Stopwatch -> {
                        if (step.intervalSeconds?.let { hasElapsed(state.startTime, it, now) } == true) {
                            moveNext(runtime, now)
                        } else {
                            runtime.copy(
                                state = state.copy(
                                    targetState = target.copy(elapsedSeconds = target.elapsedSeconds + 1)
                                )
                            )
                        }
                    }
                    is ExerciseTargetState.Manual -> {
                        if (step.intervalSeconds?.let { hasElapsed(state.startTime, it, now) } == true) {
                            moveNext(runtime, now)
                        } else {
                            runtime
                        }
                    }
                }
            }
            is RestState -> {
                if (state.remainingSeconds <= 1) {
                    moveNext(runtime, now)
                } else {
                    runtime.copy(state = state.copy(remainingSeconds = state.remainingSeconds - 1))
                }
            }
        }
    }

    private fun onFinishExercise(
        runtime: WorkoutExecutionRuntime,
        now: Instant,
    ): WorkoutExecutionRuntime {
        val state = runtime.state as? ExerciseState ?: return runtime
        expiredAmrapAt(runtime, state.stepIndex, now)?.let { loop ->
            return exitAmrap(runtime, loop, now)
        }
        return moveNext(runtime, now)
    }

    private fun onSkip(
        runtime: WorkoutExecutionRuntime,
        now: Instant,
    ): WorkoutExecutionRuntime = when (val state = runtime.state) {
        is EntryState -> startWorkout(runtime, state.startStepIndex, now)
        is ExerciseState, is RestState -> moveNext(runtime, now)
        is PausedState, FinishedState -> runtime
    }

    private fun onPause(
        runtime: WorkoutExecutionRuntime,
        now: Instant,
    ): WorkoutExecutionRuntime {
        val active = runtime.state as? RunningState ?: return runtime
        return runtime.copy(state = PausedState(active, pausedAt = now))
    }

    private fun onResume(
        runtime: WorkoutExecutionRuntime,
        now: Instant,
    ): WorkoutExecutionRuntime {
        val paused = runtime.state as? PausedState ?: return runtime
        val pausedDuration = (now - paused.pausedAt).coerceAtLeast(Duration.ZERO)
        val resumedState = when (val previous = paused.previous) {
            is ExerciseState -> previous.copy(startTime = previous.startTime + pausedDuration)
            else -> previous
        }
        return runtime.copy(
            state = resumedState,
            amrapStartedAt = runtime.amrapStartedAt.mapValues { (_, startedAt) ->
                startedAt + pausedDuration
            }
        )
    }

    private fun startWorkout(
        runtime: WorkoutExecutionRuntime,
        startIndex: Int,
        now: Instant,
    ): WorkoutExecutionRuntime {
        val safeStartIndex = startIndex.takeIf { it in runtime.plan.steps.indices } ?: 0
        return enterStep(runtime, safeStartIndex, now)
    }

    private fun moveNext(
        runtime: WorkoutExecutionRuntime,
        now: Instant,
    ): WorkoutExecutionRuntime {
        val currentIndex = when (val state = runtime.state) {
            is ExerciseState -> state.stepIndex
            is RestState -> state.stepIndex
            is PausedState -> state.previous.stepIndexOrNull() ?: return runtime
            is EntryState -> return startWorkout(runtime, state.startStepIndex, now)
            FinishedState -> return runtime
        }
        return advanceFromStep(runtime, currentIndex, now)
    }

    private fun advanceFromStep(
        runtime: WorkoutExecutionRuntime,
        completedStepIndex: Int,
        now: Instant,
    ): WorkoutExecutionRuntime {
        expiredAmrapAt(runtime, completedStepIndex, now)?.let { loop ->
            return exitAmrap(runtime, loop, now)
        }
        val endingLoop = runtime.plan.amrapLoops.firstOrNull {
            it.endStepIndex == completedStepIndex
        }
        if (endingLoop != null) {
            val startedAt = runtime.amrapStartedAt[endingLoop.startStepIndex] ?: now
            if (!hasElapsed(startedAt, endingLoop.durationSeconds, now)) {
                return enterStep(runtime, endingLoop.startStepIndex, now)
            }
            val withoutLoop = runtime.copy(
                amrapStartedAt = runtime.amrapStartedAt - endingLoop.startStepIndex
            )
            return enterStep(withoutLoop, endingLoop.endStepIndex + 1, now)
        }
        return enterStep(runtime, completedStepIndex + 1, now)
    }

    private fun enterStep(
        runtime: WorkoutExecutionRuntime,
        stepIndex: Int,
        now: Instant,
    ): WorkoutExecutionRuntime {
        if (stepIndex !in runtime.plan.steps.indices) {
            return runtime.copy(state = FinishedState)
        }
        val withActiveLoops = runtime.copy(
            amrapStartedAt = runtime.plan.amrapLoops
                .filter { stepIndex in it.startStepIndex..it.endStepIndex }
                .fold(runtime.amrapStartedAt) { startedAt, loop ->
                    if (loop.startStepIndex in startedAt) startedAt
                    else startedAt + (loop.startStepIndex to now)
                }
        )
        return when (val step = withActiveLoops.plan.steps[stepIndex]) {
            is ExecutionStep.ExerciseStep -> withActiveLoops.copy(
                state = ExerciseState(
                    stepIndex = stepIndex,
                    targetState = createExerciseTargetState(step),
                    startTime = now,
                )
            )
            is ExecutionStep.RestStep -> {
                val remaining = intervalRestRemaining(
                    runtime = withActiveLoops,
                    restStepIndex = stepIndex,
                    restStep = step,
                    now = now,
                )
                if (remaining <= 0) {
                    advanceFromStep(withActiveLoops, stepIndex, now)
                } else {
                    withActiveLoops.copy(
                        state = RestState(stepIndex = stepIndex, remainingSeconds = remaining)
                    )
                }
            }
        }
    }

    private fun intervalRestRemaining(
        runtime: WorkoutExecutionRuntime,
        restStepIndex: Int,
        restStep: ExecutionStep.RestStep,
        now: Instant,
    ): Int {
        val intervalSeconds = restStep.intervalSeconds ?: return restStep.durationSeconds
        val previousState = runtime.state.activeStateOrNull() as? ExerciseState
        val previousStep = runtime.plan.steps.getOrNull(restStepIndex - 1) as? ExecutionStep.ExerciseStep
        if (
            previousState?.stepIndex != restStepIndex - 1 ||
            previousStep?.intervalSeconds != intervalSeconds
        ) {
            return intervalSeconds
        }
        val elapsedSeconds = (now - previousState.startTime).inWholeSeconds.coerceAtLeast(0)
        return (intervalSeconds.toLong() - elapsedSeconds).coerceAtLeast(0).toInt()
    }

    private fun exitAmrap(
        runtime: WorkoutExecutionRuntime,
        loop: AmrapLoop,
        now: Instant,
    ): WorkoutExecutionRuntime {
        val withoutLoop = runtime.copy(
            amrapStartedAt = runtime.amrapStartedAt - loop.startStepIndex
        )
        return enterStep(withoutLoop, loop.endStepIndex + 1, now)
    }

    private fun expiredAmrapAt(
        runtime: WorkoutExecutionRuntime,
        stepIndex: Int,
        now: Instant,
    ): AmrapLoop? {
        val loop = runtime.plan.amrapLoops.firstOrNull {
            stepIndex in it.startStepIndex..it.endStepIndex
        } ?: return null
        val startedAt = runtime.amrapStartedAt[loop.startStepIndex] ?: return null
        return loop.takeIf { hasElapsed(startedAt, it.durationSeconds, now) }
    }

    private fun hasElapsed(startTime: Instant, seconds: Int, now: Instant): Boolean =
        (now - startTime).inWholeSeconds >= seconds.toLong()

    private fun createExerciseTargetState(
        step: ExecutionStep.ExerciseStep
    ): ExerciseTargetState = when (step.quantity.type) {
        QuantityType.DURATION -> ExerciseTargetState.Countdown(step.quantity.value)
        QuantityType.REPS,
        QuantityType.REPS_PER_SIDE,
        QuantityType.DISTANCE -> ExerciseTargetState.Manual
    }
}
