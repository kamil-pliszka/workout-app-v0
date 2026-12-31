package com.pl.myworkoutapp.ui.execution

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.pl.myworkoutapp.domain.WorkoutHydrator
import com.pl.myworkoutapp.domain.execution.ExecutionEventProcessor
import com.pl.myworkoutapp.domain.execution.ExecutionEventResolver
import com.pl.myworkoutapp.domain.execution.ExecutionPlanBuilder
import com.pl.myworkoutapp.domain.execution.ExecutionSignalHandler
import com.pl.myworkoutapp.domain.execution.ExecutionSignalResolver
import com.pl.myworkoutapp.domain.execution.ExecutionStateMachine
import com.pl.myworkoutapp.domain.execution.ExecutionTimer
import com.pl.myworkoutapp.domain.execution.PlatformEffects
import com.pl.myworkoutapp.domain.execution.SoundType
import com.pl.myworkoutapp.domain.execution.WorkoutExecutionEngine
import com.pl.myworkoutapp.domain.execution.WorkoutExecutionRuntimeFactory
import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import com.pl.myworkoutapp.domain.model.workout.asString
import com.pl.myworkoutapp.domain.usecase.EstimateWorkoutMetricsUseCase
import com.pl.myworkoutapp.domain.usecase.PrepareWorkoutExecutionUseCase
import com.pl.myworkoutapp.domain.usecase.ResolveWorkoutExercisesUseCase
import com.pl.myworkoutapp.ui.FakeAppSettingRepository
import com.pl.myworkoutapp.ui.FakeWorkoutRepository
import com.pl.myworkoutapp.ui.app.AppStateHolder
import com.pl.myworkoutapp.ui.navigation.AppNavigator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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
class WorkoutExecutionViewModelTest {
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
    fun preparationFailureShowsErrorAndClosesScreen() = runTest {
        val repository = FakeWorkoutRepository().apply {
            workoutFailure = IllegalStateException("load failed")
        }
        val persistenceScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val viewModel = createViewModel(repository, persistenceScope)
        val store = ViewModelStore().apply { put("workout-execution", viewModel) }

        val events = listOf(viewModel.events.first(), viewModel.events.first())

        assertTrue(events[0] is WorkoutExecutionEvent.ShowError)
        assertEquals(WorkoutExecutionEvent.Close, events[1])
        store.clear()
        persistenceScope.coroutineContext[Job]?.cancel()
    }

    @Test
    fun cancellationDuringPreparationDoesNotBecomeUiError() = runTest {
        val repository = FakeWorkoutRepository().apply {
            workoutFailure = CancellationException("cancelled")
        }
        val persistenceScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val viewModel = createViewModel(repository, persistenceScope)
        val store = ViewModelStore().apply { put("workout-execution", viewModel) }
        val events = mutableListOf<WorkoutExecutionEvent>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect(events::add)
        }

        assertTrue(events.isEmpty())
        assertEquals(WorkoutExecutionUiState.Loading, viewModel.state.value)
        collector.cancel()
        store.clear()
        persistenceScope.coroutineContext[Job]?.cancel()
    }

    private fun createViewModel(
        repository: FakeWorkoutRepository,
        persistenceScope: CoroutineScope,
    ) = WorkoutExecutionViewModel(
        savedStateHandle = SavedStateHandle(
            mapOf("workoutId" to WorkoutId.Custom(55L).asString()),
        ),
        appNavigator = AppNavigator(),
        appStateHolder = AppStateHolder(),
        appSettingRepository = FakeAppSettingRepository(),
        engine = WorkoutExecutionEngine(
            stateMachine = ExecutionStateMachine(),
            timer = ExecutionTimer(),
            signalResolver = ExecutionSignalResolver(),
            eventResolver = ExecutionEventResolver(),
            eventProcessor = ExecutionEventProcessor { },
            persistenceScope = persistenceScope,
        ),
        executionSignalHandler = ExecutionSignalHandler(NoOpPlatformEffects),
        prepareWorkoutExecutionUC = PrepareWorkoutExecutionUseCase(
            hydrator = WorkoutHydrator(
                repository,
                ResolveWorkoutExercisesUseCase(repository),
                EstimateWorkoutMetricsUseCase(),
            ),
            resolveWorkoutExerciseUC = ResolveWorkoutExercisesUseCase(repository),
            repository = repository,
        ),
        executionRuntimeFactory = WorkoutExecutionRuntimeFactory(ExecutionPlanBuilder()),
    )

    private object NoOpPlatformEffects : PlatformEffects {
        override fun keepScreenOn(enabled: Boolean) = Unit
        override fun vibrate(durationMs: Long) = Unit
        override fun playSound(type: SoundType) = Unit
        override fun speak(text: String) = Unit
    }
}
