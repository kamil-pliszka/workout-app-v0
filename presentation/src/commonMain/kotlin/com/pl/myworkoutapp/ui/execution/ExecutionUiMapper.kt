package com.pl.myworkoutapp.ui.execution

import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.workout.WorkoutExercise
import com.pl.myworkoutapp.domain.model.workout.WorkoutSession
import com.pl.myworkoutapp.ui.common.asUiText
import com.pl.myworkoutapp.ui.execution.WorkoutExecutionUiState.*
import com.pl.myworkoutapp.domain.execution.*
import com.pl.myworkoutapp.ui.exercises.qtyValueAsUiText
import com.pl.myworkoutapp.ui.workouts.ExerciseUiItem
import com.pl.myworkoutapp.ui.workouts.toUiBase
import kotlin.math.roundToInt
import myworkoutapplication.presentation.generated.resources.Res
import myworkoutapplication.presentation.generated.resources.execution_entry_resume
import myworkoutapplication.presentation.generated.resources.execution_entry_start
import myworkoutapplication.presentation.generated.resources.execution_exercise_title
import myworkoutapplication.presentation.generated.resources.execution_finished_title
import myworkoutapplication.presentation.generated.resources.execution_paused_title
import myworkoutapplication.presentation.generated.resources.execution_rest_title

/**
 * Adapter:
 * WorkoutExecutionRuntime -> WorkoutExecutionUiState
 *
 * Odpowiada za:
 * transformację runtime na dane dla Compose
 * wybór current/next exercise
 * progress
 * mapowanie phase -> UiPhase
 *
 * Nie powinien:
 *
 * zmieniać runtime
 * wykonywać logiki workflow
 */

fun WorkoutExecutionRuntime.toUiState(): WorkoutExecutionUiState {
    val current = currentExecutionStepOrNull()
    val currentStepIndex = state.stepIndexOrNull() ?: -1
    val stateValue = state
    //val next = nextExerciseOrNull(currentStepIndex + 1)
    val next = when (stateValue) {
        is EntryState -> {
            nextExerciseOrNull(stateValue.startStepIndex)
        }
        else -> {
            nextExerciseOrNull(currentStepIndex + 1)
        }
    }
    val currentExercise = (current as? ExecutionStep.ExerciseStep)
        ?.toUiExercise()
    val nextExercise = next?.toUiExercise()
    val progress = calculateProgress()

    return when (stateValue) {
        is EntryState -> Entry(
            title = if (stateValue.startStepIndex == 0)
                Res.string.execution_entry_start.asUiText()
            else
                Res.string.execution_entry_resume.asUiText(),
            nextExercise = nextExercise,
            progress = progress,
            remainingSeconds = stateValue.remainingSeconds,
            canPause = true,
            canSkip = true
        )

        is ExerciseState -> {
            val currentStep = requireNotNull(current as? ExecutionStep.ExerciseStep)
            Exercise(
                title = Res.string.execution_exercise_title.asUiText(),
                currentExercise = requireNotNull(currentExercise),
                nextExercise = nextExercise,
                target = currentStep.toUiTarget(stateValue.targetState),
                progress = progress,
                canPause = true,
                canSkip = true
            )
        }

        is RestState -> Rest(
            title = Res.string.execution_rest_title.asUiText(),
            progress = progress,
            nextExercise = nextExercise,
            remainingSeconds = stateValue.remainingSeconds,
            canPause = true,
            canSkip = true,
        )

        is FinishedState -> session.toFinishedUiState()

        is PausedState -> Paused(
            title = Res.string.execution_paused_title.asUiText(),
            currentExercise = currentExercise,
            progress = progress
        )
    }

}

internal fun WorkoutSession.toFinishedUiState() = Finished(
    title = Res.string.execution_finished_title.asUiText(),
    caloriesBurned = calories.roundToInt(),
)

fun ExecutionStep.ExerciseStep.toUiExercise(): UiExercise = WorkoutExercise(
    exercise.id, quantity
).toUiBase(exercise).let { exeBase: ExerciseUiItem ->
    UiExercise(
        exerciseId = exeBase.exerciseId,
        title = exeBase.name,
        image = exeBase.image,
        quantityLabel = exeBase.quantityValue.qtyValueAsUiText(exeBase.quantityType),
    )
}

private fun ExecutionStep.ExerciseStep.toUiTarget(
    currentExecution: ExerciseTargetState
): UiExerciseTarget {
    return when (quantity.type) {
        QuantityType.DURATION -> {
            UiExerciseTarget.Duration(
                remainingSeconds =
                    (currentExecution as? ExerciseTargetState.Countdown)
                        ?.remainingSeconds
                        ?: 0
            )
        }

        QuantityType.REPS,
        QuantityType.REPS_PER_SIDE -> {
            UiExerciseTarget.Reps(
                reps = quantity.value
            )
        }

        QuantityType.DISTANCE -> {
            UiExerciseTarget.Distance(
                meters = quantity.value
            )
        }
    }
}
