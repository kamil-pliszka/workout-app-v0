package com.pl.myworkoutapp.domain.execution

import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.execution.SoundType

/**
 * Wyznacza sygnały ([ExecutionSignal]) na podstawie przejścia ze starego stanu
 * do nowego stanu w odpowiedzi na komendę sterującą.
 *
 * Czysty przelicznik różnic w stanie runtime'u (np. start ćwiczenia, połowa czasu ćwiczenia).
 */
class ExecutionSignalResolver {

    fun resolve(
        old: WorkoutExecutionRuntime,
        command: ExecutionCommand,
        new: WorkoutExecutionRuntime
    ): List<ExecutionSignal> {
        return buildList {
            addAll(resolveStart(old, new))
            if (isHalfTime(old, command, new)) {
                add(
                    ExecutionSignal.Speak(SpeechText.HalfTime)
                )
            }
            // inne efekty...
        }
    }

    private fun resolveStart(
        old: WorkoutExecutionRuntime,
        new: WorkoutExecutionRuntime,
    ): List<ExecutionSignal> {
        if (
            old.state !is ExerciseState &&
            new.state is ExerciseState
        ) {
            return listOf(
                ExecutionSignal.Vibrate(),
                ExecutionSignal.PlaySound(SoundType.START)
            )
        }
        return emptyList()
    }

    private fun isHalfTime(
        old: WorkoutExecutionRuntime,
        command: ExecutionCommand,
        new: WorkoutExecutionRuntime,
    ): Boolean {
        if (command != ExecutionCommand.Tick) {
            return false
        }

        if (new.state !is ExerciseState) {
            return false
        }
        if (old.state !is ExerciseState) {
            return false
        }

        val step = new.currentExecutionStepOrNull() as? ExecutionStep.ExerciseStep ?: return false

        if (step.quantity.type != QuantityType.DURATION) {
            return false
        }

        val total = step.quantity.value

        if (total < 20) {
            return false
        }

        val oldRemaining = (old.state.targetState as? ExerciseTargetState.Countdown)?.remainingSeconds
            ?: return false
        val newRemaining = (new.state.targetState as? ExerciseTargetState.Countdown)?.remainingSeconds
            ?: return false

        val half = total / 2

        @Suppress("ConvertTwoComparisonsToRangeCheck")
        return (oldRemaining > half && newRemaining <= half)
    }
}
