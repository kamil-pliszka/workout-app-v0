package com.pl.myworkoutapp.domain.usecase

import com.pl.myworkoutapp.domain.WorkoutRepository
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExercise
import com.pl.myworkoutapp.domain.model.exercise.CustomExercise
import com.pl.myworkoutapp.domain.model.exercise.Equipment
import com.pl.myworkoutapp.domain.model.exercise.Exercise
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.ExerciseType
import com.pl.myworkoutapp.domain.model.exercise.MuscleGroup
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.plan.PlanId
import com.pl.myworkoutapp.domain.model.plan.TrainingPlan
import com.pl.myworkoutapp.domain.model.workout.CustomWorkout
import com.pl.myworkoutapp.domain.model.workout.PerformedExercise
import com.pl.myworkoutapp.domain.model.workout.Workout
import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import com.pl.myworkoutapp.domain.model.workout.WorkoutSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class ExerciseCompletedUseCaseTest {

    @Test
    fun skippedExercise_isRecordedWithoutDurationOrCalories() = runBlocking {
        val repository = FakeWorkoutRepository(session())
        ExerciseCompletedUseCase(repository).execute(
            weightKg = 75.0,
            sessionId = 1L,
            exercise = exercise(),
            quantity = Quantity(QuantityType.REPS, 10),
            actualQuantityValue = null,
            startTime = Instant.fromEpochSeconds(100),
            endTime = Instant.fromEpochSeconds(130),
            progress = 0.5f,
        )

        assertNull(repository.savedExercise?.actualQuantityValue)
        assertEquals(0.0, repository.savedExercise?.calories)
        assertEquals(5.0, repository.updatedSession?.executionTime)
        assertEquals(4.0, repository.updatedSession?.calories)
        assertEquals(0.5f, repository.updatedSession?.progress)
    }

    @Test
    fun negativeElapsedTime_isClampedToZero() = runBlocking {
        val repository = FakeWorkoutRepository(session())
        ExerciseCompletedUseCase(repository).execute(
            weightKg = 75.0,
            sessionId = 1L,
            exercise = exercise(),
            quantity = Quantity(QuantityType.REPS, 10),
            actualQuantityValue = 6,
            startTime = Instant.fromEpochSeconds(130),
            endTime = Instant.fromEpochSeconds(100),
            progress = 0.5f,
        )

        assertEquals(5.0, repository.updatedSession?.executionTime)
        assertEquals(0.0, repository.savedExercise?.calories)
        assertEquals(6, repository.savedExercise?.actualQuantityValue)
        assertEquals(Instant.fromEpochSeconds(130), repository.savedExercise?.endTime)
    }

    private class FakeWorkoutRepository(
        private val initialSession: WorkoutSession,
    ) : WorkoutRepository {
        var savedExercise: PerformedExercise? = null
        var updatedSession: WorkoutSession? = null

        override fun observeExercises(): Flow<List<Exercise>> = emptyFlow()
        override suspend fun getCustomExercises(): List<CustomExercise> = emptyList()
        override suspend fun getBuiltinExercises(): List<BuiltInExercise> = emptyList()
        override suspend fun getAllExercises(): List<Exercise> = emptyList()
        override suspend fun getPlans(): List<TrainingPlan> = emptyList()
        override suspend fun savePlan(plan: TrainingPlan) = Unit
        override suspend fun insertSession(session: WorkoutSession): WorkoutSession = session
        override suspend fun updateSession(session: WorkoutSession) = Unit
        override suspend fun getHistory(): List<WorkoutSession> = emptyList()
        override suspend fun getWorkouts(): List<Workout> = emptyList()
        override suspend fun getWorkout(workoutId: WorkoutId): Workout = error("Not used in this test")
        override suspend fun getExercise(exerciseId: ExerciseId): Exercise = error("Not used in this test")
        override suspend fun saveCustomWorkout(customWorkout: CustomWorkout) = WorkoutId.Custom(1L)
        override suspend fun saveCustomExercise(customExercise: CustomExercise) = ExerciseId.Custom(1L)
        override fun observeCustomExercises(): Flow<List<CustomExercise>> = emptyFlow()
        override fun observeLatestBasedOn(builtinIds: Set<WorkoutId.BuiltIn>): Flow<List<CustomWorkout>> = emptyFlow()
        override fun observeLatestBasedOnIds(builtinIds: Set<WorkoutId.BuiltIn>): Flow<List<WorkoutId.Custom>> = emptyFlow()
        override fun observeMainCustomWorkouts(): Flow<List<CustomWorkout>> = emptyFlow()
        override fun observeMainCustomWorkoutsIds(): Flow<List<WorkoutId.Custom>> = emptyFlow()
        override suspend fun findLatestBasedOn(builtInId: WorkoutId.BuiltIn): CustomWorkout? = null
        override suspend fun deleteWorkout(id: WorkoutId.Custom) = Unit
        override suspend fun deleteCustomExercise(id: ExerciseId.Custom) = Unit
        override suspend fun findLatestWorkoutSession(planId: PlanId?, workoutId: WorkoutId): WorkoutSession? = null
        override suspend fun updateSessionCurrentStep(sessionId: Long, currentStepIndex: Int) = Unit
        override suspend fun finishWorkoutSession(sessionId: Long, endTime: Instant) = Unit
        override suspend fun insertPerformedExercise(performedExercise: PerformedExercise) = Unit
        override suspend fun getPerformedExercises(sessionId: Long): List<PerformedExercise> = emptyList()
        override suspend fun getWorkoutSession(sessionId: Long): WorkoutSession = initialSession
        override suspend fun completeExercise(
            performedExercise: PerformedExercise,
            sessionUpdate: WorkoutSession,
        ) {
            savedExercise = performedExercise
            updatedSession = sessionUpdate
        }
    }

    private companion object {
        fun exercise() = CustomExercise(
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
        )

        fun session() = WorkoutSession(
            id = 1L,
            planId = null,
            workoutId = WorkoutId.Custom(1L),
            startTime = Instant.fromEpochSeconds(0),
            endTime = null,
            progress = 0f,
            completed = false,
            estimatedDuration = 60,
            estimatedCalories = 100,
            executionTime = 5.0,
            calories = 4.0,
            currentStepIndex = null,
            performedExercises = emptyList(),
        )
    }
}
