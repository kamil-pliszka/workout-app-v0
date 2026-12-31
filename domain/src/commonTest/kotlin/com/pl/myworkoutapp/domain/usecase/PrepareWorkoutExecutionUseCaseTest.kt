package com.pl.myworkoutapp.domain.usecase

import com.pl.myworkoutapp.domain.WorkoutHydrator
import com.pl.myworkoutapp.domain.model.Difficulty
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.exercise.asExerciseId
import com.pl.myworkoutapp.domain.model.workout.CustomWorkout
import com.pl.myworkoutapp.domain.model.workout.WorkoutExercise
import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import com.pl.myworkoutapp.domain.model.workout.WorkoutSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking

class PrepareWorkoutExecutionUseCaseTest {

    @Test
    fun startsNewSessionWithWeightAdjustedCalories() = runBlocking {
        val repository = FakeWorkoutRepository()
        val workout = workout()
        repository.workout = workout
        val useCase = createUseCase(repository)

        val result = useCase.execute(
            planId = null,
            workoutId = workout.id,
            weightKg = 70.0,
        )

        assertEquals(1, repository.insertedSessions.size)
        assertEquals(99L, result.session.id)
        assertEquals(workout.id, result.session.workoutId)
        assertEquals(490, result.session.estimatedCalories)
        assertEquals(0f, result.session.progress)
        assertFalse(result.session.completed)
        assertNull(result.session.endTime)
        assertEquals(setOf(BuiltInExerciseId.PUSH_UP.asExerciseId()), result.exercises.map { it.id }.toSet())
    }

    @Test
    fun resumesExistingIncompleteSessionWithoutInsertingAnother() = runBlocking {
        val repository = FakeWorkoutRepository()
        val workout = workout()
        repository.workout = workout
        val currentSession = WorkoutSession(
            id = 17L,
            planId = null,
            workoutId = workout.id,
            startTime = kotlin.time.Clock.System.now(),
            endTime = null,
            progress = 0.4f,
            completed = false,
            estimatedDuration = workout.estimatedDuration,
            estimatedCalories = 490,
            executionTime = 40.0,
            calories = 5.0,
            currentStepIndex = 3,
            performedExercises = emptyList(),
        )
        repository.latestSession = currentSession
        val useCase = createUseCase(repository)

        val result = useCase.execute(planId = null, workoutId = workout.id, weightKg = 70.0)

        assertEquals(currentSession, result.session)
        assertEquals(emptyList(), repository.insertedSessions)
    }

    private fun createUseCase(repository: FakeWorkoutRepository) = PrepareWorkoutExecutionUseCase(
        hydrator = WorkoutHydrator(
            repository,
            ResolveWorkoutExercisesUseCase(repository),
            EstimateWorkoutMetricsUseCase(),
        ),
        resolveWorkoutExerciseUC = ResolveWorkoutExercisesUseCase(repository),
        repository = repository,
    )

    private fun workout() = CustomWorkout(
        id = WorkoutId.Custom(1L),
        name = "Test workout",
        description = "Description",
        imageUri = null,
        basedOn = null,
        difficulty = Difficulty.BEGINNER,
        items = listOf(
            WorkoutExercise(
                BuiltInExerciseId.PUSH_UP.asExerciseId(),
                Quantity(QuantityType.DURATION, 3600),
            ),
        ),
        estimatedDuration = 3600,
        baseKcalPerKg = 7.0,
    )
}
