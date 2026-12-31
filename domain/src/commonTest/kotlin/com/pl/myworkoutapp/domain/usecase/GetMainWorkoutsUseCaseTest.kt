package com.pl.myworkoutapp.domain.usecase

import com.pl.myworkoutapp.domain.WorkoutHydrator
import com.pl.myworkoutapp.domain.WorkoutRepository
import com.pl.myworkoutapp.domain.model.Difficulty
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExercise
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseRegistry
import com.pl.myworkoutapp.domain.model.exercise.CustomExercise
import com.pl.myworkoutapp.domain.model.exercise.Exercise
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.toBuiltInExerciseId
import com.pl.myworkoutapp.domain.model.plan.PlanId
import com.pl.myworkoutapp.domain.model.plan.TrainingPlan
import com.pl.myworkoutapp.domain.model.workout.CustomWorkout
import com.pl.myworkoutapp.domain.model.workout.BuiltInWorkoutRegistry
import com.pl.myworkoutapp.domain.model.workout.PerformedExercise
import com.pl.myworkoutapp.domain.model.workout.Workout
import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import com.pl.myworkoutapp.domain.model.workout.WorkoutSession
import com.pl.myworkoutapp.domain.model.workout.WorkoutWithMetrics
import com.pl.myworkoutapp.domain.model.workout.toBuiltInWorkoutId
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class GetMainWorkoutsUseCaseTest {

    private class FakeWorkoutRepository(
        private val customWorkout: CustomWorkout,
    ) : WorkoutRepository {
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
        override suspend fun getWorkout(workoutId: WorkoutId): Workout = when (workoutId) {
            is WorkoutId.BuiltIn -> BuiltInWorkoutRegistry.get(workoutId.toBuiltInWorkoutId())
            is WorkoutId.Custom -> customWorkout
        }
        override suspend fun getExercise(exerciseId: ExerciseId): Exercise = when (exerciseId) {
            is ExerciseId.BuiltIn -> BuiltInExerciseRegistry.get(exerciseId.toBuiltInExerciseId())
            is ExerciseId.Custom -> error("Unexpected custom exercise")
        }
        override suspend fun saveCustomWorkout(customWorkout: CustomWorkout) = WorkoutId.Custom(1L)
        override suspend fun saveCustomExercise(customExercise: CustomExercise) = ExerciseId.Custom(1L)
        override fun observeCustomExercises(): Flow<List<CustomExercise>> = emptyFlow()
        override fun observeLatestBasedOn(builtinIds: Set<WorkoutId.BuiltIn>): Flow<List<CustomWorkout>> = flowOf(emptyList())
        override fun observeLatestBasedOnIds(builtinIds: Set<WorkoutId.BuiltIn>): Flow<List<WorkoutId.Custom>> = emptyFlow()
        override fun observeMainCustomWorkouts(): Flow<List<CustomWorkout>> = flowOf(listOf(customWorkout))
        override fun observeMainCustomWorkoutsIds(): Flow<List<WorkoutId.Custom>> = emptyFlow()
        override suspend fun findLatestBasedOn(builtInId: WorkoutId.BuiltIn): CustomWorkout? = null
        override suspend fun deleteWorkout(id: WorkoutId.Custom) = Unit
        override suspend fun deleteCustomExercise(id: ExerciseId.Custom) = Unit
        override suspend fun findLatestWorkoutSession(planId: PlanId?, workoutId: WorkoutId): WorkoutSession? = null
        override suspend fun updateSessionCurrentStep(sessionId: Long, currentStepIndex: Int) = Unit
        override suspend fun finishWorkoutSession(sessionId: Long, endTime: Instant) = Unit
        override suspend fun insertPerformedExercise(performedExercise: PerformedExercise) = Unit
        override suspend fun getPerformedExercises(sessionId: Long): List<PerformedExercise> = emptyList()
        override suspend fun getWorkoutSession(sessionId: Long): WorkoutSession = error("Not used")
        override suspend fun completeExercise(
            performedExercise: PerformedExercise,
            sessionUpdate: WorkoutSession,
        ) = Unit
    }

    @Test
    fun weightChange_recalculatesEstimatedKcal() = runBlocking {
        val customWorkout = CustomWorkout(
            id = WorkoutId.Custom(1L),
            name = "Custom",
            description = null,
            imageUri = null,
            basedOn = null,
            difficulty = Difficulty.BEGINNER,
            items = emptyList(),
            estimatedDuration = 60,
            baseKcalPerKg = 2.0,
        )
        val repository = FakeWorkoutRepository(customWorkout)
        val resolveExercises = ResolveWorkoutExercisesUseCase(repository)
        val estimateMetrics = EstimateWorkoutMetricsUseCase()
        val hydrator = WorkoutHydrator(repository, resolveExercises, estimateMetrics)
        val useCase = GetMainWorkoutsUseCase(repository, hydrator)
        val weightFlow = MutableStateFlow(70.0)
        val emissions = mutableListOf<List<WorkoutWithMetrics>>()

        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            useCase.execute(weightFlow).take(2).collect { emissions.add(it) }
        }

        repeat(20) {
            if (emissions.isNotEmpty()) return@repeat
            yield()
        }
        assertEquals(1, emissions.size)
        weightFlow.value = 80.0
        collector.join()

        val customEmissions = emissions.map { result ->
            result.first { it.workout.id == customWorkout.id }.metrics.estimatedKcal
        }
        assertEquals(listOf(140, 160), customEmissions)
    }
}
