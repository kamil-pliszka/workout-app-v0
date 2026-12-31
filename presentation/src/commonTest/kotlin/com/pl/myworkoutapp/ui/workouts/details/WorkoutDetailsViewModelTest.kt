package com.pl.myworkoutapp.ui.workouts.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.pl.myworkoutapp.domain.ExerciseDescriptionProvider
import com.pl.myworkoutapp.domain.WorkoutHydrator
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import com.pl.myworkoutapp.domain.usecase.DeleteCustomWorkoutAndResolveFallbackUseCase
import com.pl.myworkoutapp.domain.usecase.EstimateWorkoutMetricsUseCase
import com.pl.myworkoutapp.domain.usecase.GetExerciseInfoUseCase
import com.pl.myworkoutapp.domain.usecase.GetExerciseWithDefaultQuantityUseCase
import com.pl.myworkoutapp.domain.usecase.GetWorkoutWithExercisesUseCase
import com.pl.myworkoutapp.domain.usecase.ResolveWorkoutExercisesUseCase
import com.pl.myworkoutapp.domain.usecase.SaveWorkoutUseCase
import com.pl.myworkoutapp.domain.usecase.ValidateAndEstimateWorkoutUseCase
import com.pl.myworkoutapp.domain.usecase.ValidateWorkoutUseCase
import com.pl.myworkoutapp.domain.model.workout.asString
import com.pl.myworkoutapp.ui.FakeAppSettingRepository
import com.pl.myworkoutapp.ui.FakeWorkoutRepository
import com.pl.myworkoutapp.ui.app.AppStateHolder
import com.pl.myworkoutapp.ui.workouts.tree.WorkoutTreeMutationHandler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutDetailsViewModelTest {
    private val mainDispatcher = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun repositoryFailureShowsErrorAndClosesScreen() = runTest {
        val repository = FakeWorkoutRepository().apply {
            workoutFailure = IllegalStateException("load failed")
        }
        val viewModel = createViewModel(repository)
        val store = ViewModelStore().apply { put("workout-details", viewModel) }

        val events = listOf(viewModel.events.first(), viewModel.events.first())

        assertTrue(events[0] is WorkoutDetailsEvent.ShowError)
        assertEquals(WorkoutDetailsEvent.Close, events[1])
        store.clear()
    }

    @Test
    fun cancellationWhileLoadingDoesNotEmitErrorOrClose() = runTest {
        val repository = FakeWorkoutRepository().apply {
            workoutFailure = CancellationException("cancelled")
        }
        val viewModel = createViewModel(repository)
        val store = ViewModelStore().apply { put("workout-details", viewModel) }
        val events = mutableListOf<WorkoutDetailsEvent>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect(events::add)
        }

        assertTrue(events.isEmpty())
        assertEquals(WorkoutDetailsMode.Loading, viewModel.state.value.mode)
        collector.cancel()
        store.clear()
    }

    private fun createViewModel(repository: FakeWorkoutRepository): WorkoutDetailsViewModel {
        val settingsRepository = FakeAppSettingRepository()
        val resolveExercises = ResolveWorkoutExercisesUseCase(repository)
        val estimateMetrics = EstimateWorkoutMetricsUseCase()
        val hydrator = WorkoutHydrator(repository, resolveExercises, estimateMetrics)
        val exerciseInteractionReducer = ExerciseInteractionReducer()

        return WorkoutDetailsViewModel(
            savedStateHandle = SavedStateHandle(
                mapOf("workoutId" to WorkoutId.Custom(55L).asString()),
            ),
            appStateHolder = AppStateHolder(),
            saveWorkoutUseCase = SaveWorkoutUseCase(
                repository,
                ValidateWorkoutUseCase(),
                resolveExercises,
                estimateMetrics,
            ),
            validateAndEstimateWorkoutUseCase = ValidateAndEstimateWorkoutUseCase(
                ValidateWorkoutUseCase(),
                estimateMetrics,
                resolveExercises,
            ),
            getWorkoutWithExercisesUseCase = GetWorkoutWithExercisesUseCase(
                hydrator,
                resolveExercises,
            ),
            getExerciseInfoUseCase = GetExerciseInfoUseCase(
                repository,
                object : ExerciseDescriptionProvider {
                    override suspend fun loadDescription(
                        exerciseId: BuiltInExerciseId,
                        languageTag: String,
                    ): String? = null
                },
                settingsRepository,
            ),
            getExerciseWithDefaultQuantityUseCase = GetExerciseWithDefaultQuantityUseCase(repository),
            deleteWorkoutUseCase = DeleteCustomWorkoutAndResolveFallbackUseCase(repository),
            workoutViewReducer = WorkoutViewReducer(exerciseInteractionReducer),
            workoutEditReducer = WorkoutEditReducer(
                exerciseInteractionReducer,
                CircuitEditorDelegate(),
                WorkoutMetadataEditorReducer(),
                WorkoutTreeMutationHandler(),
            ),
            sessionCoordinator = WorkoutSessionCoordinator(),
            appSettingRepository = settingsRepository,
        )
    }
}
