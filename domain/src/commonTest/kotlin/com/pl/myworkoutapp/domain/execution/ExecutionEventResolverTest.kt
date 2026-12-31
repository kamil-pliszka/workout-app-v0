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
import kotlin.test.assertTrue
import kotlin.time.Instant

class ExecutionEventResolverTest {

    private val resolver = ExecutionEventResolver()

    @Test
    fun skip_activeExercise_emitsSkippedInsteadOfCompleted() {
        val runtime = runtime(
            state = ExerciseState(
                stepIndex = 0,
                targetState = ExerciseTargetState.Manual,
                startTime = Instant.fromEpochSeconds(100),
            ),
            steps = listOf(exerciseStep()),
        )

        val events = resolver.resolve(
            old = runtime,
            new = runtime.copy(state = FinishedState),
            command = ExecutionCommand.Skip,
            now = Instant.fromEpochSeconds(110),
        )

        assertIs<ExecutionEvent.ExerciseSkipped>(events.first())
        assertTrue(events.none { it is ExecutionEvent.ExerciseCompleted })
    }

    @Test
    fun completedExercise_emitsCompletedWithActiveTimestamps() {
        val startTime = Instant.fromEpochSeconds(100)
        val endTime = Instant.fromEpochSeconds(110)
        val runtime = runtime(
            state = ExerciseState(0, ExerciseTargetState.Manual, startTime),
            steps = listOf(exerciseStep(), ExecutionStep.RestStep(10)),
        )

        val events = resolver.resolve(
            old = runtime,
            new = runtime.copy(state = RestState(1, 10)),
            command = ExecutionCommand.FinishExercise,
            now = endTime,
        )

        val event = assertIs<ExecutionEvent.ExerciseCompleted>(events.first())
        assertEquals(startTime, event.startTime)
        assertEquals(endTime, event.endTime)
    }

    @Test
    fun amrapSingleExerciseRound_emitsCompletionWhenIndexRepeats() {
        val runtime = runtime(
            state = ExerciseState(0, ExerciseTargetState.Manual, Instant.fromEpochSeconds(100)),
            steps = listOf(exerciseStep()),
            loops = listOf(AmrapLoop(0, 0, durationSeconds = 60)),
            amrapStartedAt = mapOf(0 to Instant.fromEpochSeconds(100)),
        )
        val nextRound = runtime.copy(
            state = ExerciseState(0, ExerciseTargetState.Manual, Instant.fromEpochSeconds(110))
        )

        val events = resolver.resolve(
            old = runtime,
            new = nextRound,
            command = ExecutionCommand.FinishExercise,
            now = Instant.fromEpochSeconds(110),
        )

        assertIs<ExecutionEvent.ExerciseCompleted>(events.first())
    }

    @Test
    fun timeLimitEndingExercise_emitsSkipped() {
        val runtime = runtime(
            state = ExerciseState(0, ExerciseTargetState.Manual, Instant.fromEpochSeconds(100)),
            steps = listOf(exerciseStep(intervalSeconds = 60)),
            loops = listOf(AmrapLoop(0, 0, durationSeconds = 120)),
            amrapStartedAt = mapOf(0 to Instant.fromEpochSeconds(100)),
        )

        val events = resolver.resolve(
            old = runtime,
            new = runtime.copy(state = FinishedState),
            command = ExecutionCommand.Tick,
            now = Instant.fromEpochSeconds(160),
        )

        assertIs<ExecutionEvent.ExerciseSkipped>(events.first())
    }

    @Test
    fun finishingManualExerciseAfterAmrapDeadline_emitsSkipped() {
        val runtime = runtime(
            state = ExerciseState(0, ExerciseTargetState.Manual, Instant.fromEpochSeconds(100)),
            steps = listOf(exerciseStep()),
            loops = listOf(AmrapLoop(0, 0, durationSeconds = 60)),
            amrapStartedAt = mapOf(0 to Instant.fromEpochSeconds(100)),
        )

        val events = resolver.resolve(
            old = runtime,
            new = runtime.copy(state = FinishedState),
            command = ExecutionCommand.FinishExercise,
            now = Instant.fromEpochSeconds(160),
        )

        assertIs<ExecutionEvent.ExerciseSkipped>(events.first())
    }

    @Test
    fun countdownCompletedAtEmomBoundary_isNotTreatedAsSkipped() {
        val runtime = runtime(
            state = ExerciseState(
                stepIndex = 0,
                targetState = ExerciseTargetState.Countdown(remainingSeconds = 1),
                startTime = Instant.fromEpochSeconds(100),
            ),
            steps = listOf(exerciseStep(intervalSeconds = 60)),
        )

        val events = resolver.resolve(
            old = runtime,
            new = runtime.copy(state = FinishedState),
            command = ExecutionCommand.Tick,
            now = Instant.fromEpochSeconds(160),
        )

        assertIs<ExecutionEvent.ExerciseCompleted>(events.first())
    }

    @Test
    fun incompleteCountdownAtEmomBoundary_emitsSkipped() {
        val runtime = runtime(
            state = ExerciseState(
                stepIndex = 0,
                targetState = ExerciseTargetState.Countdown(remainingSeconds = 5),
                startTime = Instant.fromEpochSeconds(100),
            ),
            steps = listOf(exerciseStep(intervalSeconds = 60)),
        )

        val events = resolver.resolve(
            old = runtime,
            new = runtime.copy(state = FinishedState),
            command = ExecutionCommand.Tick,
            now = Instant.fromEpochSeconds(160),
        )

        assertIs<ExecutionEvent.ExerciseSkipped>(events.first())
    }

    private fun exerciseStep(intervalSeconds: Int? = null) = ExecutionStep.ExerciseStep(
        exercise = CustomExercise(
            id = ExerciseId.Custom(1L),
            name = "Exercise",
            description = null,
            imageUri = null,
            basedOn = null,
            muscle = MuscleGroup.CORE,
            exerciseType = ExerciseType.STRENGTH,
            equipment = Equipment.BODYWEIGHT,
            met = 5.0,
            quantityType = QuantityType.REPS,
            defaultQuantityValue = 10,
            secondsPerRep = 1.0,
        ),
        quantity = Quantity(QuantityType.REPS, 10),
        intervalSeconds = intervalSeconds,
    )

    private fun runtime(
        state: RuntimeState,
        steps: List<ExecutionStep>,
        loops: List<AmrapLoop> = emptyList(),
        amrapStartedAt: Map<Int, Instant> = emptyMap(),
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
            baseKcalPerKg = 1.0,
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
            performedExercises = emptyList(),
        ),
        plan = ExecutionPlan(steps = steps, amrapLoops = loops),
        state = state,
        weightKg = 75.0,
        amrapStartedAt = amrapStartedAt,
    )
}
