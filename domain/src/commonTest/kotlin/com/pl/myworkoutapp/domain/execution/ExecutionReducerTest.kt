package com.pl.myworkoutapp.domain.execution

import com.pl.myworkoutapp.domain.model.Difficulty
import com.pl.myworkoutapp.domain.model.exercise.CustomExercise
import com.pl.myworkoutapp.domain.model.exercise.Equipment
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.ExerciseType
import com.pl.myworkoutapp.domain.model.exercise.MuscleGroup
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.workout.CustomWorkout
import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import com.pl.myworkoutapp.domain.model.workout.WorkoutSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.time.Instant

class ExecutionReducerTest {

    private val reducer = ExecutionReducer()
    private val stateMachine = ExecutionStateMachine()
    private val now = Instant.fromEpochSeconds(100)

    @Test
    fun entryTick_withOutOfBoundsHighStartStepIndex_fallsBackToZero() {
        val steps = listOf(
            exerciseStep(id = 1L, durationSeconds = 30),
            ExecutionStep.RestStep(durationSeconds = 15)
        )
        val runtime = runtime(
            steps = steps,
            state = EntryState(remainingSeconds = 1, startStepIndex = 99)
        )

        val result = reducer.reduce(runtime, ExecutionAction.Tick, now)

        val state = assertIs<ExerciseState>(result.state)
        assertEquals(0, state.stepIndex)
        assertNotNull(result.currentExecutionStepOrNull())
        assertEquals(steps[0], result.currentExecutionStepOrNull())
    }

    @Test
    fun entryTick_withNegativeStartStepIndex_fallsBackToZero() {
        val steps = listOf(
            exerciseStep(id = 1L, durationSeconds = 30)
        )
        val runtime = runtime(
            steps = steps,
            state = EntryState(remainingSeconds = 1, startStepIndex = -3)
        )

        val result = reducer.reduce(runtime, ExecutionAction.Tick, now)

        val state = assertIs<ExerciseState>(result.state)
        assertEquals(0, state.stepIndex)
        assertEquals(steps[0], result.currentExecutionStepOrNull())
    }

    @Test
    fun entryTick_withValidStartStepIndex_startsAtRequestedStep() {
        val steps = listOf(
            exerciseStep(id = 1L, durationSeconds = 30),
            ExecutionStep.RestStep(durationSeconds = 15),
            exerciseStep(id = 2L, durationSeconds = 45)
        )
        val runtime = runtime(
            steps = steps,
            state = EntryState(remainingSeconds = 1, startStepIndex = 2)
        )

        val result = reducer.reduce(runtime, ExecutionAction.Tick, now)

        val state = assertIs<ExerciseState>(result.state)
        assertEquals(2, state.stepIndex)
        assertEquals(steps[2], result.currentExecutionStepOrNull())
    }

    @Test
    fun entryTick_withEmptyPlan_finishesWorkout() {
        val runtime = runtime(
            steps = emptyList(),
            state = EntryState(remainingSeconds = 1, startStepIndex = 3)
        )

        val result = reducer.reduce(runtime, ExecutionAction.Tick, now)

        assertIs<FinishedState>(result.state)
    }

    @Test
    fun reducer_delegatesEquivalentActionToStateMachine() {
        val runtime = runtime(
            steps = listOf(exerciseStep(id = 1L, durationSeconds = 30)),
            state = EntryState(remainingSeconds = 1, startStepIndex = 0)
        )

        val reducerResult = reducer.reduce(runtime, ExecutionAction.Tick, now)
        val machineResult = stateMachine.transition(runtime, ExecutionCommand.Tick, now)

        assertEquals(machineResult, reducerResult)
    }

    private fun exerciseStep(
        id: Long,
        durationSeconds: Int
    ) = ExecutionStep.ExerciseStep(
        exercise = CustomExercise(
            id = ExerciseId.Custom(id),
            name = "Exercise $id",
            description = null,
            imageUri = null,
            basedOn = null,
            muscle = MuscleGroup.CORE,
            exerciseType = ExerciseType.STRENGTH,
            equipment = Equipment.BODYWEIGHT,
            met = 5.0,
            quantityType = QuantityType.DURATION,
            defaultQuantityValue = durationSeconds
        ),
        quantity = Quantity(
            type = QuantityType.DURATION,
            value = durationSeconds
        )
    )

    private fun runtime(
        steps: List<ExecutionStep>,
        state: RuntimeState
    ) = WorkoutExecutionRuntime(
        workout = CustomWorkout(
            id = WorkoutId.Custom(1L),
            name = "Test Workout",
            description = null,
            imageUri = null,
            basedOn = null,
            difficulty = Difficulty.BEGINNER,
            items = emptyList(),
            estimatedDuration = 60,
            baseKcalPerKg = 1.0
        ),
        session = WorkoutSession(
            id = 1L,
            planId = null,
            workoutId = WorkoutId.Custom(1L),
            startTime = Instant.fromEpochSeconds(0),
            endTime = null,
            progress = 0f,
            completed = false,
            estimatedDuration = 60,
            estimatedCalories = 100,
            executionTime = 0.0,
            calories = 0.0,
            currentStepIndex = null,
            performedExercises = emptyList()
        ),
        plan = ExecutionPlan(steps = steps),
        state = state,
        weightKg = 75.0
    )
}
