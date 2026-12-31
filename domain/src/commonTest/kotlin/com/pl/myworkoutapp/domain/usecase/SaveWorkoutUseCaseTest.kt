package com.pl.myworkoutapp.domain.usecase

import com.pl.myworkoutapp.domain.model.Difficulty
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.exercise.asExerciseId
import com.pl.myworkoutapp.domain.model.workout.CustomWorkout
import com.pl.myworkoutapp.domain.model.workout.WorkoutExercise
import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking

class SaveWorkoutUseCaseTest {
    @Test
    fun validWorkoutIsSavedWithEstimatedMetrics() = runBlocking {
        val repository = FakeWorkoutRepository()
        val useCase = SaveWorkoutUseCase(
            repository = repository,
            validateWorkoutUseCase = ValidateWorkoutUseCase(),
            resolveWorkoutExercisesUC = ResolveWorkoutExercisesUseCase(repository),
            estimateWorkoutMetricsUC = EstimateWorkoutMetricsUseCase(),
        )

        val result = useCase.execute(validWorkout(3600))

        assertEquals(SaveWorkoutResult.Success(WorkoutId.Custom(42L)), result)
        assertEquals(3600, repository.savedWorkout?.estimatedDuration)
        assertEquals(7.0, repository.savedWorkout?.baseKcalPerKg)
    }

    @Test
    fun invalidWorkoutReturnsErrorsWithoutSaving() = runBlocking {
        val repository = FakeWorkoutRepository()
        val useCase = SaveWorkoutUseCase(
            repository = repository,
            validateWorkoutUseCase = ValidateWorkoutUseCase(),
            resolveWorkoutExercisesUC = ResolveWorkoutExercisesUseCase(repository),
            estimateWorkoutMetricsUC = EstimateWorkoutMetricsUseCase(),
        )

        val result = useCase.execute(validWorkout(1).copy(items = emptyList()))

        val validation = assertIs<SaveWorkoutResult.ValidationError>(result)
        assertEquals(listOf(WorkoutValidationError.EmptyWorkout), validation.errors)
        assertNull(repository.savedWorkout)
    }

    private fun validWorkout(durationSeconds: Int) = CustomWorkout(
        id = WorkoutId.Custom(1L),
        name = "Test workout",
        description = "Description",
        imageUri = null,
        basedOn = null,
        difficulty = Difficulty.BEGINNER,
        items = listOf(
            WorkoutExercise(
                BuiltInExerciseId.PUSH_UP.asExerciseId(),
                Quantity(QuantityType.DURATION, durationSeconds),
            ),
        ),
        estimatedDuration = 0,
        baseKcalPerKg = 0.0,
    )
}
