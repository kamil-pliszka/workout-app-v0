package com.pl.myworkoutapp.ui

import com.pl.myworkoutapp.domain.AppSettingRepository
import com.pl.myworkoutapp.domain.StorageSupport
import com.pl.myworkoutapp.domain.WorkoutRepository
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExercise
import com.pl.myworkoutapp.domain.model.exercise.CustomExercise
import com.pl.myworkoutapp.domain.model.exercise.Exercise
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.plan.PlanId
import com.pl.myworkoutapp.domain.model.plan.TrainingPlan
import com.pl.myworkoutapp.domain.model.user.Gender
import com.pl.myworkoutapp.domain.model.user.Settings
import com.pl.myworkoutapp.domain.model.user.UserProfile
import com.pl.myworkoutapp.domain.model.workout.CustomWorkout
import com.pl.myworkoutapp.domain.model.workout.PerformedExercise
import com.pl.myworkoutapp.domain.model.workout.Workout
import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import com.pl.myworkoutapp.domain.model.workout.WorkoutSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

internal class FakeAppSettingRepository : AppSettingRepository {
    private val language = MutableStateFlow("en")
    private val profile = MutableStateFlow(
        UserProfile(
            name = null,
            weightKg = null,
            birthYear = null,
            gender = null,
            photoPath = null,
        ),
    )
    private val settings = MutableStateFlow(Settings())

    override val languageFlow: Flow<String> = language
    override val userProfileFlow: Flow<UserProfile> = profile
    override val weightFlow: Flow<Double> = profile.map { it.weightKg?.toDouble() ?: 100.0 }
    override val settingsFlow: Flow<Settings> = settings
    var settingsSaveFailure: Throwable? = null

    override suspend fun getLanguageOnce(): String = language.value
    override suspend fun updateLanguage(language: String) {
        this.language.value = language
    }

    override suspend fun save(userProfile: UserProfile) {
        profile.value = userProfile
    }

    override suspend fun saveSettings(settings: Settings) {
        settingsSaveFailure?.let { throw it }
        this.settings.value = settings
    }

    override suspend fun clearAllSettings() {
        profile.value = UserProfile(null, null, null, Gender.UNSPECIFIED, null)
        settings.value = Settings()
    }
}

internal class FakeStorageSupport : StorageSupport {
    val deletedPaths = mutableListOf<String>()
    var cleanupTemporaryCalls: Int = 0
    override suspend fun logStorage() = Unit
    override suspend fun cleanupTemporary() {
        cleanupTemporaryCalls++
    }
    override suspend fun copyTmpToFinal(fromPath: String, toFilename: String): String = toFilename
    override suspend fun exists(path: String): Boolean = false
    override suspend fun delete(path: String) {
        deletedPaths += path
    }
}

internal class FakeWorkoutRepository : WorkoutRepository {
    var clearAllDataFailure: Throwable? = null
    var clearAllDataCalls: Int = 0
    var workoutFailure: Throwable? = null
    var exerciseFailure: Throwable? = null
    var exerciseSaveFailure: Throwable? = null
    var exerciseSaveCalls: Int = 0
    val savedExercises = mutableListOf<CustomExercise>()

    override fun observeExercises(): Flow<List<Exercise>> = emptyFlow()
    override suspend fun getCustomExercises(): List<CustomExercise> = emptyList()
    override suspend fun getBuiltinExercises(): List<BuiltInExercise> = emptyList()
    override suspend fun getAllExercises(): List<Exercise> = emptyList()
    override suspend fun getPlans(): List<TrainingPlan> = emptyList()
    override suspend fun clearAllData() {
        clearAllDataCalls++
        clearAllDataFailure?.let { throw it }
    }
    override suspend fun savePlan(plan: TrainingPlan) = Unit
    override suspend fun insertSession(session: WorkoutSession): WorkoutSession = session
    override suspend fun updateSession(session: WorkoutSession) = Unit
    override suspend fun getHistory(): List<WorkoutSession> = emptyList()
    override suspend fun getWorkouts(): List<Workout> = emptyList()
    override suspend fun getWorkout(workoutId: WorkoutId): Workout {
        workoutFailure?.let { throw it }
        error("Unexpected getWorkout($workoutId)")
    }

    var exerciseToReturn: Exercise? = null

    override suspend fun getExercise(exerciseId: ExerciseId): Exercise {
        exerciseFailure?.let { throw it }
        return exerciseToReturn ?: error("Unexpected getExercise($exerciseId)")
    }

    override suspend fun saveCustomWorkout(customWorkout: CustomWorkout): WorkoutId.Custom =
        error("Unexpected saveCustomWorkout")

    override suspend fun saveCustomExercise(customExercise: CustomExercise): ExerciseId.Custom {
        exerciseSaveCalls++
        exerciseSaveFailure?.let { throw it }
        savedExercises += customExercise
        return ExerciseId.Custom(1L)
    }

    override fun observeCustomExercises(): Flow<List<CustomExercise>> = emptyFlow()
    override fun observeLatestBasedOn(
        builtinIds: Set<WorkoutId.BuiltIn>,
    ): Flow<List<CustomWorkout>> = emptyFlow()

    override fun observeLatestBasedOnIds(
        builtinIds: Set<WorkoutId.BuiltIn>,
    ): Flow<List<WorkoutId.Custom>> = emptyFlow()

    override fun observeMainCustomWorkouts(): Flow<List<CustomWorkout>> = emptyFlow()
    override fun observeMainCustomWorkoutsIds(): Flow<List<WorkoutId.Custom>> = emptyFlow()
    override suspend fun findLatestBasedOn(builtInId: WorkoutId.BuiltIn): CustomWorkout? = null
    var exerciseDeleteFailure: Throwable? = null
    var exerciseDeleteCalls: Int = 0
    val deletedExerciseIds = mutableListOf<ExerciseId.Custom>()

    override suspend fun deleteCustomExercise(id: ExerciseId.Custom) {
        exerciseDeleteCalls++
        exerciseDeleteFailure?.let { throw it }
        deletedExerciseIds += id
    }

    override suspend fun deleteWorkout(id: WorkoutId.Custom) = Unit
    override suspend fun findLatestWorkoutSession(
        planId: PlanId?,
        workoutId: WorkoutId,
    ): WorkoutSession? = null

    override suspend fun updateSessionCurrentStep(sessionId: Long, currentStepIndex: Int) = Unit
    override suspend fun finishWorkoutSession(sessionId: Long, endTime: Instant) = Unit
    override suspend fun insertPerformedExercise(performedExercise: PerformedExercise) = Unit
    override suspend fun getPerformedExercises(sessionId: Long): List<PerformedExercise> = emptyList()
    override suspend fun getWorkoutSession(sessionId: Long): WorkoutSession =
        error("Unexpected getWorkoutSession($sessionId)")

    override suspend fun completeExercise(
        performedExercise: PerformedExercise,
        sessionUpdate: WorkoutSession,
    ) = Unit
}
