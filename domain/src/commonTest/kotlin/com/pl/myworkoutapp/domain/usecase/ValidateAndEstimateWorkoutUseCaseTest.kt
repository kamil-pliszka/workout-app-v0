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
import kotlinx.coroutines.runBlocking

class ValidateAndEstimateWorkoutUseCaseTest {

    @Test
    fun validWorkoutReturnsEstimatedDurationAndCalories() = runBlocking {
        val repository = FakeWorkoutRepository()
        val useCase = ValidateAndEstimateWorkoutUseCase(
            validateWorkout = ValidateWorkoutUseCase(),
            metricsUseCase = EstimateWorkoutMetricsUseCase(),
            resolveWorkoutExercisesUC = ResolveWorkoutExercisesUseCase(repository),
        )

        val result = useCase.execute(validWorkout(), weightKg = 70.0)

        assertEquals(SaveWorkoutEditorResult.Success(3600, 490), result)
    }

    @Test
    fun invalidWorkoutReturnsValidationErrorsWithoutResolvingExercises() = runBlocking {
        val repository = FakeWorkoutRepository()
        val useCase = ValidateAndEstimateWorkoutUseCase(
            validateWorkout = ValidateWorkoutUseCase(),
            metricsUseCase = EstimateWorkoutMetricsUseCase(),
            resolveWorkoutExercisesUC = ResolveWorkoutExercisesUseCase(repository),
        )

        val result = useCase.execute(validWorkout().copy(items = emptyList()), weightKg = 70.0)

        val error = assertIs<SaveWorkoutEditorResult.Error>(result)
        assertEquals(listOf(WorkoutValidationError.EmptyWorkout), error.errors)
    }

    private fun validWorkout() = CustomWorkout(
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
        estimatedDuration = 0,
        baseKcalPerKg = 0.0,
    )
}
