package com.pl.myworkoutapp.ui.exercises

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.pl.myworkoutapp.domain.model.exercise.CustomExercise
import com.pl.myworkoutapp.domain.model.exercise.Equipment
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.ExerciseType
import com.pl.myworkoutapp.domain.model.exercise.MuscleGroup
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.exercise.asString
import com.pl.myworkoutapp.ui.FakeStorageSupport
import com.pl.myworkoutapp.ui.FakeWorkoutRepository
import com.pl.myworkoutapp.ui.app.AppStateHolder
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseEditorViewModelTest {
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
    fun editingNameUpdatesDirtyStateAndDismissOpensConfirmation() = runTest {
        val viewModel = createViewModel()
        val store = ViewModelStore().apply { put("exercise-editor", viewModel) }

        viewModel.onAction(ExerciseEditorAction.NameChanged("New exercise"))

        assertEquals("New exercise", viewModel.state.value.exercise.name)
        assertTrue(viewModel.state.value.isDirty)
        viewModel.onAction(ExerciseEditorAction.OnDismissRequest)
        assertTrue(viewModel.state.value.showConfirmDiscard)
        store.clear()
    }

    @Test
    fun invalidDraftDoesNotStartSave() = runTest {
        val viewModel = createViewModel()
        val store = ViewModelStore().apply { put("exercise-editor", viewModel) }

        viewModel.onAction(ExerciseEditorAction.OnSaveAction)

        assertFalse(viewModel.state.value.isValid)
        assertFalse(viewModel.state.value.isSaving)
        assertTrue(viewModel.state.value.errors.isNotEmpty())
        store.clear()
    }

    @Test
    fun successfulSaveEmitsCompletionAndClearsDirtyState() = runTest {
        val repository = FakeWorkoutRepository()
        val viewModel = createViewModel(repository)
        val store = ViewModelStore().apply { put("exercise-editor", viewModel) }
        makeDraftValid(viewModel)

        viewModel.onAction(ExerciseEditorAction.OnSaveAction)
        val message = viewModel.events.first()
        val completed = viewModel.events.first()

        assertTrue(message is ExerciseEditorEvent.ShowMessage)
        assertEquals(ExerciseEditorEvent.Completed(ExerciseId.Custom(1L), true), completed)
        assertEquals(1, repository.exerciseSaveCalls)
        assertEquals("Test exercise", repository.savedExercises.single().name)
        assertFalse(viewModel.state.value.isDirty)
        assertFalse(viewModel.state.value.isSaving)
        store.clear()
    }

    @Test
    fun repositoryFailureEmitsErrorAndResetsSavingState() = runTest {
        val repository = FakeWorkoutRepository().apply {
            exerciseSaveFailure = IllegalStateException("save failed")
        }
        val viewModel = createViewModel(repository)
        val store = ViewModelStore().apply { put("exercise-editor", viewModel) }
        makeDraftValid(viewModel)

        viewModel.onAction(ExerciseEditorAction.OnSaveAction)
        val event = viewModel.events.first()

        assertTrue(event is ExerciseEditorEvent.ShowError)
        assertEquals(1, repository.exerciseSaveCalls)
        assertFalse(viewModel.state.value.isSaving)
        store.clear()
    }

    @Test
    fun cancellationDoesNotEmitError() = runTest {
        val repository = FakeWorkoutRepository().apply {
            exerciseSaveFailure = CancellationException("cancelled")
        }
        val viewModel = createViewModel(repository)
        val store = ViewModelStore().apply { put("exercise-editor", viewModel) }
        val events = mutableListOf<ExerciseEditorEvent>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect(events::add)
        }
        makeDraftValid(viewModel)

        viewModel.onAction(ExerciseEditorAction.OnSaveAction)

        assertEquals(1, repository.exerciseSaveCalls)
        assertTrue(events.isEmpty())
        assertFalse(viewModel.state.value.isSaving)
        collector.cancel()
        store.clear()
    }

    @Test
    fun deleteActionShowsConfirmDialogForExistingCustomExercise() = runTest {
        val customId = ExerciseId.Custom(5L)
        val existingExercise = CustomExercise(
            id = customId,
            name = "Push Up",
            description = "Desc",
            imageUri = "pushup.jpg",
            basedOn = null,
            muscle = MuscleGroup.CHEST,
            exerciseType = ExerciseType.STRENGTH,
            equipment = Equipment.BODYWEIGHT,
            met = 4.0,
            quantityType = QuantityType.DURATION,
            defaultQuantityValue = 10,
        )
        val repository = FakeWorkoutRepository().apply { exerciseToReturn = existingExercise }
        val viewModel = createViewModel(repository = repository, exerciseId = customId)
        val store = ViewModelStore().apply { put("exercise-editor", viewModel) }

        viewModel.onAction(ExerciseEditorAction.OnDeleteAction)
        assertTrue(viewModel.state.value.showConfirmDelete)

        viewModel.onAction(ExerciseEditorAction.OnDeleteCancel)
        assertFalse(viewModel.state.value.showConfirmDelete)
        store.clear()
    }

    @Test
    fun deleteConfirmRemovesCustomExerciseDeletesImageAndEmitsEvents() = runTest {
        val customId = ExerciseId.Custom(5L)
        val existingExercise = CustomExercise(
            id = customId,
            name = "Push Up",
            description = "Desc",
            imageUri = "pushup.jpg",
            basedOn = null,
            muscle = MuscleGroup.CHEST,
            exerciseType = ExerciseType.STRENGTH,
            equipment = Equipment.BODYWEIGHT,
            met = 4.0,
            quantityType = QuantityType.DURATION,
            defaultQuantityValue = 10,
        )
        val repository = FakeWorkoutRepository().apply { exerciseToReturn = existingExercise }
        val storageSupport = FakeStorageSupport()
        val viewModel = createViewModel(
            repository = repository,
            storageSupport = storageSupport,
            exerciseId = customId,
        )
        val store = ViewModelStore().apply { put("exercise-editor", viewModel) }

        viewModel.onAction(ExerciseEditorAction.OnDeleteConfirm)

        val messageEvent = viewModel.events.first()
        val deletedEvent = viewModel.events.first()

        assertTrue(messageEvent is ExerciseEditorEvent.ShowMessage)
        assertEquals(ExerciseEditorEvent.Deleted(customId), deletedEvent)
        assertEquals(1, repository.exerciseDeleteCalls)
        assertEquals(customId, repository.deletedExerciseIds.single())
        assertEquals(listOf("pushup.jpg"), storageSupport.deletedPaths)
        store.clear()
    }

    @Test
    fun deleteConfirmFailureEmitsShowError() = runTest {
        val customId = ExerciseId.Custom(5L)
        val existingExercise = CustomExercise(
            id = customId,
            name = "Push Up",
            description = "Desc",
            imageUri = "pushup.jpg",
            basedOn = null,
            muscle = MuscleGroup.CHEST,
            exerciseType = ExerciseType.STRENGTH,
            equipment = Equipment.BODYWEIGHT,
            met = 4.0,
            quantityType = QuantityType.DURATION,
            defaultQuantityValue = 10,
        )
        val repository = FakeWorkoutRepository().apply {
            exerciseToReturn = existingExercise
            exerciseDeleteFailure = IllegalStateException("Delete failed")
        }
        val viewModel = createViewModel(repository = repository, exerciseId = customId)
        val store = ViewModelStore().apply { put("exercise-editor", viewModel) }

        viewModel.onAction(ExerciseEditorAction.OnDeleteConfirm)
        val event = viewModel.events.first()

        assertTrue(event is ExerciseEditorEvent.ShowError)
        assertEquals(1, repository.exerciseDeleteCalls)
        store.clear()
    }

    @Test
    fun deleteActionIgnoredForNewExercise() = runTest {
        val repository = FakeWorkoutRepository()
        val viewModel = createViewModel(repository = repository, exerciseId = ExerciseId.Custom.NEW)
        val store = ViewModelStore().apply { put("exercise-editor", viewModel) }

        viewModel.onAction(ExerciseEditorAction.OnDeleteAction)

        assertFalse(viewModel.state.value.showConfirmDelete)
        assertEquals(0, repository.exerciseDeleteCalls)
        store.clear()
    }

    private fun makeDraftValid(viewModel: ExerciseEditorViewModel) {
        viewModel.onAction(ExerciseEditorAction.NameChanged("Test exercise"))
        viewModel.onAction(ExerciseEditorAction.OnImagePicked("temporary-image.jpg"))
        viewModel.onAction(ExerciseEditorAction.MuscleChanged(MuscleGroup.CHEST))
        viewModel.onAction(ExerciseEditorAction.ExerciseTypeChanged(ExerciseType.STRENGTH))
        viewModel.onAction(ExerciseEditorAction.EquipmentChanged(Equipment.BODYWEIGHT))
        viewModel.onAction(ExerciseEditorAction.MetChanged("3.5"))
        viewModel.onAction(ExerciseEditorAction.QuantityTypeChanged(QuantityType.DURATION))
        viewModel.onAction(ExerciseEditorAction.DefaultQuantityValueChanged("30"))
    }

    private fun createViewModel(
        repository: FakeWorkoutRepository = FakeWorkoutRepository(),
        storageSupport: FakeStorageSupport = FakeStorageSupport(),
        exerciseId: ExerciseId = ExerciseId.Custom.NEW,
    ) = ExerciseEditorViewModel(
        repository = repository,
        storageSupport = storageSupport,
        savedStateHandle = SavedStateHandle(
            mapOf("exerciseId" to exerciseId.asString()),
        ),
        appStateHolder = AppStateHolder(),
    )
}
