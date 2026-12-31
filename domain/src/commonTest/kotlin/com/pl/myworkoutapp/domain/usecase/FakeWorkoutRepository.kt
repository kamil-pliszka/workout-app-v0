package com.pl.myworkoutapp.domain.usecase

import com.pl.myworkoutapp.domain.WorkoutRepository
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseRegistry
import com.pl.myworkoutapp.domain.model.exercise.CustomExercise
import com.pl.myworkoutapp.domain.model.exercise.Exercise
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.toBuiltInExerciseId
import com.pl.myworkoutapp.domain.model.plan.PlanId
import com.pl.myworkoutapp.domain.model.plan.TrainingPlan
import com.pl.myworkoutapp.domain.model.workout.BuiltInWorkoutRegistry
import com.pl.myworkoutapp.domain.model.workout.CustomWorkout
import com.pl.myworkoutapp.domain.model.workout.PerformedExercise
import com.pl.myworkoutapp.domain.model.workout.Workout
import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import com.pl.myworkoutapp.domain.model.workout.WorkoutSession
import com.pl.myworkoutapp.domain.model.workout.toBuiltInWorkoutId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlin.time.Instant

internal class FakeWorkoutRepository : WorkoutRepository {
    var workout: Workout? = null
    var latestSession: WorkoutSession? = null
    var savedWorkout: CustomWorkout? = null
    val insertedSessions = mutableListOf<WorkoutSession>()

    override fun observeExercises(): Flow<List<Exercise>> = emptyFlow()
    override suspend fun getCustomExercises(): List<CustomExercise> = emptyList()
    override suspend fun getBuiltinExercises() =
        com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId.entries.map(BuiltInExerciseRegistry::get)
    override suspend fun getAllExercises(): List<Exercise> = getBuiltinExercises()
    override suspend fun getPlans(): List<TrainingPlan> = emptyList()
    override suspend fun savePlan(plan: TrainingPlan) = Unit
    override suspend fun insertSession(session: WorkoutSession): WorkoutSession =
        session.copy(id = 99L).also { insertedSessions += it }
    override suspend fun updateSession(session: WorkoutSession) = Unit
    override suspend fun getHistory(): List<WorkoutSession> = emptyList()
    override suspend fun getWorkouts(): List<Workout> = listOfNotNull(workout)
    override suspend fun getWorkout(workoutId: WorkoutId): Workout = workout ?: when (workoutId) {
        is WorkoutId.BuiltIn -> BuiltInWorkoutRegistry.get(workoutId.toBuiltInWorkoutId())
        is WorkoutId.Custom -> error("No custom workout configured")
    }

    override suspend fun getExercise(exerciseId: ExerciseId): Exercise = when (exerciseId) {
        is ExerciseId.BuiltIn -> BuiltInExerciseRegistry.get(exerciseId.toBuiltInExerciseId())
        is ExerciseId.Custom -> error("Unexpected custom exercise: $exerciseId")
    }

    override suspend fun saveCustomWorkout(customWorkout: CustomWorkout): WorkoutId.Custom {
        savedWorkout = customWorkout
        return WorkoutId.Custom(42L)
    }

    override suspend fun saveCustomExercise(customExercise: CustomExercise): ExerciseId.Custom =
        error("Unexpected saveCustomExercise")

    override fun observeCustomExercises(): Flow<List<CustomExercise>> = emptyFlow()
    override fun observeLatestBasedOn(builtinIds: Set<WorkoutId.BuiltIn>): Flow<List<CustomWorkout>> =
        flowOf(emptyList())
    override fun observeLatestBasedOnIds(builtinIds: Set<WorkoutId.BuiltIn>): Flow<List<WorkoutId.Custom>> =
        flowOf(emptyList())
    override fun observeMainCustomWorkouts(): Flow<List<CustomWorkout>> = flowOf(emptyList())
    override fun observeMainCustomWorkoutsIds(): Flow<List<WorkoutId.Custom>> = flowOf(emptyList())
    override suspend fun findLatestBasedOn(builtInId: WorkoutId.BuiltIn): CustomWorkout? = null
    override suspend fun deleteWorkout(id: WorkoutId.Custom) = Unit
    override suspend fun deleteCustomExercise(id: ExerciseId.Custom) = Unit
    override suspend fun findLatestWorkoutSession(
        planId: PlanId?,
        workoutId: WorkoutId,
    ): WorkoutSession? = latestSession

    override suspend fun updateSessionCurrentStep(sessionId: Long, currentStepIndex: Int) = Unit
    override suspend fun finishWorkoutSession(sessionId: Long, endTime: Instant) = Unit
    override suspend fun insertPerformedExercise(performedExercise: PerformedExercise) = Unit
    override suspend fun getPerformedExercises(sessionId: Long): List<PerformedExercise> = emptyList()
    override suspend fun getWorkoutSession(sessionId: Long): WorkoutSession =
        error("Unexpected getWorkoutSession")

    override suspend fun completeExercise(
        performedExercise: PerformedExercise,
        sessionUpdate: WorkoutSession,
    ) = Unit
}
