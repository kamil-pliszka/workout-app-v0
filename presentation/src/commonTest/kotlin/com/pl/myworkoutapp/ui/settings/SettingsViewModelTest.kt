package com.pl.myworkoutapp.ui.settings

import androidx.lifecycle.ViewModelStore
import com.pl.myworkoutapp.domain.model.user.Settings
import com.pl.myworkoutapp.ui.FakeAppSettingRepository
import com.pl.myworkoutapp.ui.FakeStorageSupport
import com.pl.myworkoutapp.ui.FakeWorkoutRepository
import com.pl.myworkoutapp.ui.app.AppStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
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
    fun savesChangedRestSettingsAndClearsDirtyFlag() = runTest {
        val repository = FakeAppSettingRepository()
        val viewModel = SettingsViewModel(repository, FakeWorkoutRepository(), FakeStorageSupport(), AppStateHolder())
        val store = ViewModelStore().apply { put("settings", viewModel) }

        viewModel.onAction(SettingsAction.OnExerciseRestChange("12"))
        viewModel.onAction(SettingsAction.OnCircuitRestChange("45"))
        viewModel.onAction(SettingsAction.OnSaveSettings)

        assertEquals(Settings(exerciseRest = 12, circuitRest = 45), repository.settingsFlow.first())
        assertFalse(viewModel.state.value.isSettingsDirty)
        store.clear()
    }

    @Test
    fun invalidRestSettingsAreNotPersisted() = runTest {
        val repository = FakeAppSettingRepository()
        val viewModel = SettingsViewModel(repository, FakeWorkoutRepository(), FakeStorageSupport(), AppStateHolder())
        val store = ViewModelStore().apply { put("settings", viewModel) }

        viewModel.onAction(SettingsAction.OnExerciseRestChange("-1"))
        viewModel.onAction(SettingsAction.OnSaveSettings)

        assertEquals(Settings(), repository.settingsFlow.first())
        assertTrue(viewModel.state.value.isSettingsDirty)
        assertTrue(viewModel.state.value.isSavingSettings.not())
        store.clear()
    }

    @Test
    fun deleteAllData_clearsRoomSettingsAndImagesAndEmitsSuccess() = runTest {
        val settingsRepository = FakeAppSettingRepository()
        settingsRepository.save(
            com.pl.myworkoutapp.domain.model.user.UserProfile(
                name = "Kamil",
                weightKg = 80f,
                birthYear = 1990,
                gender = com.pl.myworkoutapp.domain.model.user.Gender.MALE,
                photoPath = "/files/profile.jpg",
            )
        )
        val workoutRepository = FakeWorkoutRepository()
        val storage = FakeStorageSupport()
        val viewModel = SettingsViewModel(
            settingsRepository,
            workoutRepository,
            storage,
            AppStateHolder(),
        )
        val store = ViewModelStore().apply { put("settings", viewModel) }
        val events = mutableListOf<SettingsEvent>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect(events::add)
        }

        viewModel.onAction(SettingsAction.OnDeleteAllDataConfirm)

        assertEquals(1, workoutRepository.clearAllDataCalls)
        assertEquals(listOf("/files/profile.jpg"), storage.deletedPaths)
        assertEquals(1, storage.cleanupTemporaryCalls)
        assertTrue(events.single() is SettingsEvent.ShowMessage)
        assertEquals("", viewModel.state.value.name)
        collector.cancel()
        store.clear()
    }

    @Test
    fun deleteAllData_failureEmitsErrorAndDoesNotDeleteFiles() = runTest {
        val settingsRepository = FakeAppSettingRepository()
        val workoutRepository = FakeWorkoutRepository().apply {
            clearAllDataFailure = IllegalStateException("database failure")
        }
        val storage = FakeStorageSupport()
        val viewModel = SettingsViewModel(
            settingsRepository,
            workoutRepository,
            storage,
            AppStateHolder(),
        )
        val store = ViewModelStore().apply { put("settings", viewModel) }
        val events = mutableListOf<SettingsEvent>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect(events::add)
        }

        viewModel.onAction(SettingsAction.OnDeleteAllDataConfirm)

        assertTrue(events.single() is SettingsEvent.ShowError)
        assertTrue(storage.deletedPaths.isEmpty())
        assertEquals(0, storage.cleanupTemporaryCalls)
        collector.cancel()
        store.clear()
    }

    @Test
    fun cancellationWhileSavingDoesNotEmitUserFacingFailure() = runTest {
        val repository = FakeAppSettingRepository().apply {
            settingsSaveFailure = CancellationException("cancelled")
        }
        val viewModel = SettingsViewModel(repository, FakeWorkoutRepository(), FakeStorageSupport(), AppStateHolder())
        val store = ViewModelStore().apply { put("settings", viewModel) }
        val events = mutableListOf<SettingsEvent>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect(events::add)
        }

        viewModel.onAction(SettingsAction.OnSaveSettings)

        assertTrue(events.isEmpty())
        assertFalse(viewModel.state.value.isSavingSettings)
        collector.cancel()
        store.clear()
    }
}
