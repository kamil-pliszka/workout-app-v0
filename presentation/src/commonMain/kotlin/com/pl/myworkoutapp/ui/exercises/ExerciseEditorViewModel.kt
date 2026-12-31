package com.pl.myworkoutapp.ui.exercises

import androidx.lifecycle.*
import com.pl.myworkoutapp.core.Log
import com.pl.myworkoutapp.core.currentTimeMilliseconds
import com.pl.myworkoutapp.core.exceptionToString
import com.pl.myworkoutapp.domain.StorageSupport
import com.pl.myworkoutapp.domain.WorkoutRepository
import com.pl.myworkoutapp.domain.model.exercise.*
import com.pl.myworkoutapp.ui.app.AppStateHolder
import com.pl.myworkoutapp.ui.common.asUiText
import com.pl.myworkoutapp.ui.common.toUiConfig
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import myworkoutapplication.presentation.generated.resources.*
import org.jetbrains.compose.resources.getString
import kotlin.coroutines.cancellation.CancellationException


private const val EXERCISE_EDITOR_TAG = "ExerciseEditorViewModel"

class ExerciseEditorViewModel(
    private val repository: WorkoutRepository,
    //private val exerciseCoordinator: ExerciseEditorCoordinator,
    //private val messageCoordinator: MessageCoordinator,
    private val storageSupport: StorageSupport,
    savedStateHandle: SavedStateHandle,
    //private val appNavigator: AppNavigator,
    private val appStateHolder: AppStateHolder,//TODO - zastanowic sie czy potrzebne, moze zrbic eventami
) : ViewModel() {
    private companion object {
        const val TAG = EXERCISE_EDITOR_TAG
    }

    private val exerciseIdParam: String =
        savedStateHandle["exerciseId"] ?: error("exerciseId is required")
    private val _state = MutableStateFlow(
        ExerciseEditorUiState(isLoading = true)
    )
    val state: StateFlow<ExerciseEditorUiState> = _state

    private val _events = Channel<ExerciseEditorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private suspend fun sendEvent(event: ExerciseEditorEvent) {
        _events.send(event)
    }


    init {
        loadExerciseFromParam()
    }

    private var isActive = false
    fun onScreenEntered() {
        if (!isActive) {
            isActive = true
            appStateHolder.setExerciseEditorActive(true)
        }
    }

    fun onScreenExited() {
        if (isActive) {
            isActive = false
            appStateHolder.setExerciseEditorActive(false)
        }
    }

    private fun loadExerciseFromParam() {
        val exerciseId = exerciseIdParam.toExerciseIdOrNull()
        requireNotNull(exerciseId) { "Invalid exerciseId" }
        when (exerciseId) {
            ExerciseId.Custom.NEW -> prepareNewExercise()
            is ExerciseId.Custom -> loadExerciseById(exerciseId)
            is ExerciseId.BuiltIn -> prepareExeBasedOnBuiltin(exerciseId)
        }
    }

    private fun prepareExeBasedOnBuiltin(exerciseId: ExerciseId.BuiltIn) {
        viewModelScope.launch {
            println("prepareExeBasedOnBuiltin: $exerciseId")
            val exercise = repository.getExercise(exerciseId)
            println("Got exercise: $exercise")
            require(exercise is BuiltInExercise) {
                "Expected BuiltInExercise"
            }
            val configBase = exerciseId.toBuiltInExerciseId().toUiConfig()
            val exeModel = exercise.toExerciseEditorUiModel().copy(
                exerciseId = ExerciseId.Custom.NEW,
                name = getString(configBase.name),
            )
            _state.value = ExerciseEditorUiState(
                exercise = exeModel,
                initialExe = exeModel,
                isLoading = false,
            )
        }
    }

    private fun prepareNewExercise() {
        viewModelScope.launch {
            println("prepare empty exercise")
            val exeModel = ExerciseEditorUiModel(
                exerciseId = ExerciseId.Custom.NEW,
                //reszta z defaulta
            )
            _state.value = ExerciseEditorUiState(
                exercise = exeModel,
                initialExe = exeModel,
                isLoading = false,
            )
        }
    }

    private fun loadExerciseById(exerciseId: ExerciseId.Custom) {
        viewModelScope.launch {
            val exercise = repository.getExercise(exerciseId)
            println("Got exercise: $exercise")
            require(exercise is CustomExercise) {
                "Expected CustomExercise"
            }
            val exeModel = exercise.toExerciseEditorUiModel()
            _state.value = ExerciseEditorUiState(
                exercise = exeModel,
                initialExe = exeModel,
                isLoading = false,
            )
        }
    }

    fun onAction(action: ExerciseEditorAction) {
        println("Got action: $action")
        when (action) {
            ExerciseEditorAction.OnDeleteAction -> {
                val customId = _state.value.exercise.exerciseId as? ExerciseId.Custom
                if (customId != null && !customId.isNew()) {
                    _state.update { it.copy(showConfirmDelete = true) }
                }
            }

            ExerciseEditorAction.OnDeleteConfirm -> {
                _state.update { it.copy(showConfirmDelete = false) }
                onDeleteExercise()
            }

            ExerciseEditorAction.OnDeleteCancel -> {
                _state.update { it.copy(showConfirmDelete = false) }
            }

            ExerciseEditorAction.OnDismissRequest -> {
                //tutaj trzeba sprawdzić czy wprowadzono jakieś zmiany, i jeśli tak, to dodać komunikat/ostrzeżenie
                if (_state.value.isDirty) {
                    _state.update { it.copy(showConfirmDiscard = true) }
                } else {
                    //appNavigator.closeDialog()
                    viewModelScope.launch {
                        sendEvent(ExerciseEditorEvent.Close)
                    }
                }
            }

            ExerciseEditorAction.OnSaveAction -> {
                onSaveExercise()
            }

            ExerciseEditorAction.OnScreenEntered -> onScreenEntered()
            ExerciseEditorAction.OnScreenExited -> onScreenExited()
            is ExerciseEditorAction.DescriptionChanged -> {
                updateAndValidate {
                    copy(
                        exercise = exercise.copy(description = action.value),
                        touchedFields = touchedFields + ExeEditorField.DESCRIPTION
                    )
                }
            }

            is ExerciseEditorAction.EquipmentChanged -> {
                updateAndValidate {
                    copy(
                        exercise = exercise.copy(equipment = action.value),
                        touchedFields = touchedFields + ExeEditorField.EQUIPMENT
                    )
                }
            }

            is ExerciseEditorAction.ExerciseTypeChanged -> {
                updateAndValidate {
                    copy(
                        exercise = exercise.copy(exerciseType = action.value),
                        touchedFields = touchedFields + ExeEditorField.EXERCISE_TYPE
                    )
                }
            }

            is ExerciseEditorAction.MetChanged -> {
                updateAndValidate {
                    copy(
                        exercise = exercise.copy(met = action.value),
                        touchedFields = touchedFields + ExeEditorField.MET
                    )
                }
            }

            is ExerciseEditorAction.MuscleChanged -> {
                updateAndValidate {
                    copy(
                        exercise = exercise.copy(muscle = action.value),
                        touchedFields = touchedFields + ExeEditorField.MUSCLE
                    )
                }
            }

            is ExerciseEditorAction.NameChanged -> {
                updateAndValidate {
                    copy(
                        exercise = exercise.copy(name = action.value),
                        touchedFields = touchedFields + ExeEditorField.NAME
                    )
                }
            }

            is ExerciseEditorAction.QuantityTypeChanged -> {
                updateAndValidate {
                    copy(
                        exercise = exercise.copy(quantityType = action.value),
                        touchedFields = touchedFields + ExeEditorField.QUANTITY_TYPE
                    )
                }
            }

            is ExerciseEditorAction.DefaultQuantityValueChanged -> {
                updateAndValidate {
                    copy(
                        exercise = exercise.copy(defaultQuantityValue = action.value),
                        touchedFields = touchedFields + ExeEditorField.DEFAULT_QUANTITY_VALUE
                    )
                }
            }

            ExerciseEditorAction.RemoveImage -> TODO()
            is ExerciseEditorAction.OnImagePicked -> {
                action.path?.let {
                    updateAndValidate {
                        copy(
                            exercise = exercise.copy(imagePath = action.path, imageChanged = true),
                            touchedFields = touchedFields + ExeEditorField.IMAGE
                        )
                    }
                }
            }

            is ExerciseEditorAction.MetersPerSecondChanged ->
                updateAndValidate {
                    copy(
                        exercise = exercise.copy(metersPerSecond = action.value),
                        touchedFields = touchedFields + ExeEditorField.METERS_PER_SECOND
                    )
                }

            is ExerciseEditorAction.SecondsPerRepChanged ->
                updateAndValidate {
                    copy(
                        exercise = exercise.copy(secondsPerRep = action.value),
                        touchedFields = touchedFields + ExeEditorField.SECONDS_PER_REP
                    )
                }
        }
    }


    override fun onCleared() {
        super.onCleared()
        println("VM onCleared: $this")
    }

    private inline fun updateAndValidate(
        crossinline block: ExerciseEditorUiState.() -> ExerciseEditorUiState
    ) {
        _state.update { current ->
            val newState = current.block()
            val updated = newState.copy(
                isDirty = newState.exercise != newState.initialExe
            )
            validate(updated)
        }
    }

    private fun validate(state: ExerciseEditorUiState): ExerciseEditorUiState = validateExerciseEditorState(state)

    private fun onSaveExercise() {
        val current = _state.value

        if (_state.value.isSaving) return

        val validated = validate(
            current.copy(touchedFields = ExeEditorField.entries.toSet())
        )

        _state.update { validated }

        if (!validated.isValid) return

        _state.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            try {
                val saveResult = persistExerciseImageUpdate(
                    storageSupport = storageSupport,
                    originalImagePath = validated.exercise.originalImagePath,
                    selectedImagePath = validated.exercise.imagePath,
                    imageChanged = validated.exercise.imageChanged,
                    newFileName = "exe_${currentTimeMilliseconds()}.jpg",
                ) { imagePath ->
                    val updatedExercise = validated.exercise.copy(
                        imagePath = imagePath,
                        originalImagePath = imagePath,
                        imageChanged = false
                    )
                    saveExercise(validated.copy(exercise = updatedExercise))
                }
                val updatedExercise = validated.exercise.copy(
                    imagePath = saveResult.imagePath,
                    originalImagePath = saveResult.imagePath,
                    imageChanged = false
                )
                val updated = validated.copy(exercise = updatedExercise)

                _state.update {
                    it.copy(
                        exercise = updated.exercise,
                        initialExe = updated.exercise,
                        isSaving = false,
                        isDirty = false
                    )
                }
                sendEvent(ExerciseEditorEvent.ShowMessage(Res.string.exercise_editor_save_success.asUiText()))
                sendEvent(
                    ExerciseEditorEvent.Completed(
                        saveResult.savedValue,
                        validated.exercise.exerciseId.isNew()
                    )
                )

            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Save failed", e)
                _state.update { it.copy(isSaving = false) }
                sendEvent(
                    ExerciseEditorEvent.ShowError(
                        Res.string.exercise_editor_save_failed.asUiText(
                            exceptionToString(e)
                        )
                    )
                )
            } finally {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    private suspend fun saveExercise(validatedState: ExerciseEditorUiState) =
        repository.saveCustomExercise(validatedState.exercise.toDomain())

    private fun onDeleteExercise() {
        val customId = _state.value.exercise.exerciseId as? ExerciseId.Custom
        if (customId == null || customId.isNew()) return

        viewModelScope.launch {
            try {
                repository.deleteCustomExercise(customId)
                val imagePath = _state.value.exercise.originalImagePath ?: _state.value.exercise.imagePath
                if (imagePath != null) {
                    deleteExerciseImageSafely(
                        storageSupport = storageSupport,
                        path = imagePath,
                        failureMessage = "Failed to delete exercise image on deletion",
                    )
                }
                sendEvent(ExerciseEditorEvent.ShowMessage(Res.string.exercise_editor_delete_success.asUiText()))
                sendEvent(ExerciseEditorEvent.Deleted(customId))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Delete custom exercise failed", e)
                sendEvent(
                    ExerciseEditorEvent.ShowError(
                        Res.string.exercise_editor_delete_failed.asUiText(
                            exceptionToString(e)
                        )
                    )
                )
            }
        }
    }

}

internal data class ExerciseImageUpdateResult<T>(
    val imagePath: String?,
    val savedValue: T,
)

internal suspend fun <T> persistExerciseImageUpdate(
    storageSupport: StorageSupport,
    originalImagePath: String?,
    selectedImagePath: String?,
    imageChanged: Boolean,
    newFileName: String,
    persist: suspend (String?) -> T,
): ExerciseImageUpdateResult<T> {
    val newImagePath = when {
        !imageChanged -> originalImagePath
        selectedImagePath == null -> null
        else -> storageSupport.copyTmpToFinal(selectedImagePath, newFileName)
    }

    val savedValue = try {
        persist(newImagePath)
    } catch (e: Exception) {
        if (newImagePath != null && newImagePath != originalImagePath) {
            deleteExerciseImageSafely(
                storageSupport,
                newImagePath,
                "Failed to delete uncommitted exercise image",
            )
        }
        throw e
    }

    if (originalImagePath != null && originalImagePath != newImagePath) {
        deleteExerciseImageSafely(
            storageSupport,
            originalImagePath,
            "Failed to delete previous exercise image",
        )
    }

    return ExerciseImageUpdateResult(newImagePath, savedValue)
}

private suspend fun deleteExerciseImageSafely(
    storageSupport: StorageSupport,
    path: String,
    failureMessage: String,
) = withContext(NonCancellable) {
    try {
        storageSupport.delete(path)
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Log.e(EXERCISE_EDITOR_TAG, failureMessage, e)
    }
}

internal fun validateExerciseEditorState(state: ExerciseEditorUiState): ExerciseEditorUiState {
    val errors = mutableMapOf<ExeEditorField, String>()
    if (state.exercise.name.isBlank()) {
        errors[ExeEditorField.NAME] = "Name cannot be empty"
    }

    //obraz jest wymagany
    if (state.exercise.imagePath == null && state.exercise.imageRes == null) {
        errors[ExeEditorField.IMAGE] = "Required"
    }

    if (state.exercise.quantityType == null) {
        errors[ExeEditorField.QUANTITY_TYPE] = "Required"
    }
    val qtyValue = state.exercise.defaultQuantityValue.toIntOrNull()
    if (qtyValue == null) {
        errors[ExeEditorField.DEFAULT_QUANTITY_VALUE] = "Required"
    } else if (qtyValue < 1) {
        errors[ExeEditorField.DEFAULT_QUANTITY_VALUE] = "Invalid"
    }
    if (state.exercise.muscle == null) {
        errors[ExeEditorField.MUSCLE] = "Required"
    }
    if (state.exercise.exerciseType == null) {
        errors[ExeEditorField.EXERCISE_TYPE] = "Required"
    }
    if (state.exercise.equipment == null) {
        errors[ExeEditorField.EQUIPMENT] = "Required"
    }
    val metValue = state.exercise.met.toDoubleOrNull()
    //https://en.wikipedia.org/wiki/Metabolic_equivalent_of_task
    if (metValue == null || metValue <= 0.0) {
        errors[ExeEditorField.MET] = "Invalid MET"
    } else if (metValue > 30.0) {
        errors[ExeEditorField.MET] = "MET too big"
    }

    when (state.exercise.quantityType) {
        QuantityType.REPS, QuantityType.REPS_PER_SIDE -> {
            val secondsPerRep = state.exercise.secondsPerRep.toDoubleOrNull()
            if (secondsPerRep == null || secondsPerRep <= 0.0) {
                errors[ExeEditorField.SECONDS_PER_REP] = "Invalid SecondsPerRep"
            } else if (secondsPerRep > 30.0) {
                errors[ExeEditorField.SECONDS_PER_REP] = "SecondsPerRep too big"
            }
        }
        QuantityType.DISTANCE -> {
            val metersPerSecond = state.exercise.metersPerSecond.toDoubleOrNull()
            if (metersPerSecond == null || !metersPerSecond.isFinite() || metersPerSecond <= 0.0) {
                errors[ExeEditorField.METERS_PER_SECOND] = "Invalid MetersPerSecond"
            } else if (metersPerSecond > 30.0) {
                errors[ExeEditorField.METERS_PER_SECOND] = "MetersPerSecond too big"
            }
        }
        else -> Unit
    }

    return state.copy(
        errors = errors,
        isValid = errors.isEmpty()
    )
}