package com.pl.myworkoutapp.domain.usecase

import com.pl.myworkoutapp.domain.AppSettingRepository
import com.pl.myworkoutapp.domain.ExerciseDescriptionProvider
import com.pl.myworkoutapp.domain.WorkoutRepository
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExercise
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseRegistry
import com.pl.myworkoutapp.domain.model.exercise.CustomExercise
import com.pl.myworkoutapp.domain.model.exercise.Exercise
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.plan.PlanId
import com.pl.myworkoutapp.domain.model.plan.TrainingPlan
import com.pl.myworkoutapp.domain.model.user.UserProfile
import com.pl.myworkoutapp.domain.model.user.Settings
import com.pl.myworkoutapp.domain.model.workout.CustomWorkout
import com.pl.myworkoutapp.domain.model.workout.PerformedExercise
import com.pl.myworkoutapp.domain.model.workout.Workout
import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import com.pl.myworkoutapp.domain.model.workout.WorkoutSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class GetExerciseInfoUseCaseTest {

    private class FakeExerciseDescriptionProvider : ExerciseDescriptionProvider {
        val loadedRequests = mutableListOf<Pair<BuiltInExerciseId, String>>()

        override suspend fun loadDescription(
            exerciseId: BuiltInExerciseId,
            languageTag: String
        ): String? {
            loadedRequests.add(exerciseId to languageTag)
            return if (exerciseId == BuiltInExerciseId.PUSH_UP) {
                "# Push Up Description ($languageTag)"
            } else {
                null
            }
        }
    }

    private class FakeAppSettingRepository(private val language: String = "pl") : AppSettingRepository {
        override val languageFlow: Flow<String> = flowOf(language)
        override val userProfileFlow: Flow<UserProfile> = flowOf(UserProfile(name = null, weightKg = null, birthYear = null, gender = null, photoPath = null))
        override val weightFlow: Flow<Double> = flowOf(70.0)
        override val settingsFlow: Flow<Settings> = flowOf(Settings())

        override suspend fun getLanguageOnce(): String = language
        override suspend fun updateLanguage(language: String) {}
        override suspend fun save(userProfile: UserProfile) {}
        override suspend fun saveSettings(settings: Settings) {}
        override suspend fun clearAllSettings() {}
    }

    private class FakeWorkoutRepository(private val exerciseMap: Map<ExerciseId, Exercise>) : WorkoutRepository {
        override suspend fun getExercise(exerciseId: ExerciseId): Exercise {
            return exerciseMap[exerciseId] ?: throw IllegalArgumentException("Exercise not found: $exerciseId")
        }

        override fun observeExercises(): Flow<List<Exercise>> = flowOf(exerciseMap.values.toList())
        override suspend fun getCustomExercises(): List<CustomExercise> = emptyList()
        override suspend fun getBuiltinExercises(): List<BuiltInExercise> = emptyList()
        override suspend fun getAllExercises(): List<Exercise> = exerciseMap.values.toList()
        override suspend fun getPlans(): List<TrainingPlan> = emptyList()
        override suspend fun savePlan(plan: TrainingPlan) {}
        override suspend fun insertSession(session: WorkoutSession): WorkoutSession = session
        override suspend fun updateSession(session: WorkoutSession) {}
        override suspend fun getHistory(): List<WorkoutSession> = emptyList()
        override suspend fun getWorkouts(): List<Workout> = emptyList()
        override suspend fun getWorkout(workoutId: WorkoutId): Workout = throw NotImplementedError()
        override suspend fun saveCustomWorkout(customWorkout: CustomWorkout): WorkoutId.Custom = WorkoutId.Custom(1L)
        override suspend fun saveCustomExercise(customExercise: CustomExercise): ExerciseId.Custom = ExerciseId.Custom(1L)
        override fun observeCustomExercises(): Flow<List<CustomExercise>> = flowOf(emptyList())
        override fun observeLatestBasedOn(builtinIds: Set<WorkoutId.BuiltIn>): Flow<List<CustomWorkout>> = flowOf(emptyList())
        override fun observeLatestBasedOnIds(builtinIds: Set<WorkoutId.BuiltIn>): Flow<List<WorkoutId.Custom>> = flowOf(emptyList())
        override fun observeMainCustomWorkouts(): Flow<List<CustomWorkout>> = flowOf(emptyList())
        override fun observeMainCustomWorkoutsIds(): Flow<List<WorkoutId.Custom>> = flowOf(emptyList())
        override suspend fun findLatestBasedOn(builtInId: WorkoutId.BuiltIn): CustomWorkout? = null
        override suspend fun deleteWorkout(id: WorkoutId.Custom) {}
        override suspend fun deleteCustomExercise(id: ExerciseId.Custom) {}
        override suspend fun findLatestWorkoutSession(planId: PlanId?, workoutId: WorkoutId): WorkoutSession? = null
        override suspend fun updateSessionCurrentStep(sessionId: Long, currentStepIndex: Int) {}
        override suspend fun finishWorkoutSession(sessionId: Long, endTime: Instant) {}
        override suspend fun insertPerformedExercise(performedExercise: PerformedExercise) {}
        override suspend fun getPerformedExercises(sessionId: Long): List<PerformedExercise> = emptyList()
        override suspend fun getWorkoutSession(sessionId: Long): WorkoutSession = throw NotImplementedError()
        override suspend fun completeExercise(performedExercise: PerformedExercise, sessionUpdate: WorkoutSession) {}
    }

    @Test
    fun returnsDescriptionForBuiltInExerciseUsingDefaultLanguage() = runBlocking {
        val pushUp = BuiltInExerciseRegistry.get(BuiltInExerciseId.PUSH_UP)
        val repo = FakeWorkoutRepository(mapOf(pushUp.id to pushUp))
        val provider = FakeExerciseDescriptionProvider()
        val settingsRepo = FakeAppSettingRepository(language = "pl")

        val useCase = GetExerciseInfoUseCase(repo, provider, settingsRepo)

        val result = useCase.execute(pushUp.id)

        assertEquals(pushUp, result.exercise)
        assertEquals("# Push Up Description (pl)", result.descriptionMarkdown)
        assertEquals(listOf(BuiltInExerciseId.PUSH_UP to "pl"), provider.loadedRequests)
    }

    @Test
    fun passesExplicitLanguageTagWhenProvided() = runBlocking {
        val pushUp = BuiltInExerciseRegistry.get(BuiltInExerciseId.PUSH_UP)
        val repo = FakeWorkoutRepository(mapOf(pushUp.id to pushUp))
        val provider = FakeExerciseDescriptionProvider()
        val settingsRepo = FakeAppSettingRepository(language = "pl")

        val useCase = GetExerciseInfoUseCase(repo, provider, settingsRepo)

        val result = useCase.execute(pushUp.id, languageTag = "en")

        assertEquals("# Push Up Description (en)", result.descriptionMarkdown)
        assertEquals(listOf(BuiltInExerciseId.PUSH_UP to "en"), provider.loadedRequests)
    }

    @Test
    fun returnsDescriptionForCustomExerciseBasedOnBuiltIn() = runBlocking {
        val pushUp = BuiltInExerciseRegistry.get(BuiltInExerciseId.PUSH_UP)
        val customPushUp = CustomExercise(
            id = ExerciseId.Custom(123L),
            name = "My Custom Push Up",
            description = "Custom note",
            imageUri = null,
            basedOn = pushUp.id,
            exerciseType = pushUp.exerciseType,
            muscle = pushUp.muscle,
            equipment = pushUp.equipment,
            quantityType = pushUp.quantityType,
            defaultQuantityValue = 15,
            secondsPerRep = 2.0,
            met = pushUp.met
        )
        val repo = FakeWorkoutRepository(mapOf(customPushUp.id to customPushUp))
        val provider = FakeExerciseDescriptionProvider()
        val settingsRepo = FakeAppSettingRepository(language = "de")

        val useCase = GetExerciseInfoUseCase(repo, provider, settingsRepo)

        val result = useCase.execute(customPushUp.id)

        assertEquals(customPushUp, result.exercise)
        assertEquals("# Push Up Description (de)", result.descriptionMarkdown)
        assertEquals(listOf(BuiltInExerciseId.PUSH_UP to "de"), provider.loadedRequests)
    }
}
