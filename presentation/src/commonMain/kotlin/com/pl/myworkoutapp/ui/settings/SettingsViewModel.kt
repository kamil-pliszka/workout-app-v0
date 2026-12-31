package com.pl.myworkoutapp.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pl.myworkoutapp.core.AppBuildInfo
import com.pl.myworkoutapp.core.Constants.PROFILE_PHOTO_FILENAME
import com.pl.myworkoutapp.core.Log
import com.pl.myworkoutapp.core.exceptionToString
import com.pl.myworkoutapp.domain.AppSettingRepository
import com.pl.myworkoutapp.domain.StorageSupport
import com.pl.myworkoutapp.domain.WorkoutRepository
import com.pl.myworkoutapp.domain.model.user.Gender
import com.pl.myworkoutapp.domain.model.user.Settings
import com.pl.myworkoutapp.domain.model.user.UserProfile
import com.pl.myworkoutapp.ui.app.AppStateHolder
import com.pl.myworkoutapp.ui.common.UiText
import com.pl.myworkoutapp.ui.common.asUiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.datetime.*
import myworkoutapplication.presentation.generated.resources.*
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Instant

class SettingsViewModel(
    private val repository: AppSettingRepository,
    private val workoutRepository: WorkoutRepository,
    private val storageSupport: StorageSupport,
    private val appStateHolder: AppStateHolder,
) : ViewModel() {
    @Suppress("PrivatePropertyName")
    private val TAG = "SettingsVM"
    private val _state = MutableStateFlow(
        prepareInitialState()
    )
    val state: StateFlow<SettingsUiState> = _state
    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        observeLang()
        observeProfile()
        observeSettings()
    }

    private fun prepareInitialState(): SettingsUiState {
        val versionHash = AppBuildInfo.VERSION_HASH
        val instant = Instant.fromEpochSeconds(AppBuildInfo.VERSION_EPOCH.toLong())
        val dateTime = instant.toLocalDateTime(TimeZoneContext.System.currentTimeZone())
        //val versionDateStr = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm").format(dateTime)
        val versionDateStr = buildString {
            append(dateTime.year)
            append(dateTime.month.number.toString().padStart(2, '0'))
            append(dateTime.day.toString().padStart(2, '0'))
            append("-")
            append(dateTime.hour.toString().padStart(2, '0'))
            append(dateTime.minute.toString().padStart(2, '0'))
        }
        return SettingsUiState(
            appVersionDate = versionDateStr,
            appVersionHash = versionHash.take(3)
        )
    }

    private fun observeLang() {
        repository.languageFlow
            .onEach { lang ->
                println("observeLang: $lang")
                _state.update {
                    it.copy(
                        //langTag = lang,
                        langLabel = langDisplayResId(lang),
                    )
                }
            }.launchIn(viewModelScope)
    }

    private fun observeProfile() {
        repository.userProfileFlow
            .onEach { profile ->
                _state.update { it.withProfile(profile) }
            }
            .onStart { _state.update { it.copy(isLoading = true) } }
            .launchIn(viewModelScope)
    }

    private fun observeSettings() {
        repository.settingsFlow
            .onEach { settings ->
                _state.update {
                    it.copy(
                        exerciseRest = settings.exerciseRest.toString(),
                        circuitRest = settings.circuitRest.toString(),
                        isSettingsDirty = false,
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    private fun langDisplayResId(tag: String): UiText? {
        return when (tag) {
            "pl" -> Res.string.lang_pl.asUiText()
            "en" -> Res.string.lang_en.asUiText()
            else -> null
        }
    }

    fun onAction(action: SettingsAction) {
        println("Got action: $action")
        when (action) {
            SettingsAction.OnDeleteAllDataClick -> {
                _state.update { it.copy(showDeleteConfirm = true) }
            }

            SettingsAction.OnDeleteAllDataCancel -> {
                _state.update { it.copy(showDeleteConfirm = false) }
            }

            SettingsAction.OnDeleteAllDataConfirm -> {
                _state.update { it.copy(showDeleteConfirm = false) }
                processDeleteAllData()
            }

            SettingsAction.OnLanguageClick -> {
                _state.update { it.copy(showLanguageChooser = true) }
            }

            SettingsAction.OnLanguageDismiss -> {
                _state.update { it.copy(showLanguageChooser = false) }
            }

            is SettingsAction.OnLanguageChoose -> {
                setLanguage(action.lang)
                _state.update { it.copy(showLanguageChooser = false) }
            }

            is SettingsAction.OnImagePicked -> {
                _state.update {
                    it.copy(
                        tmpPhotoPath = action.path ?: it.tmpPhotoPath,
                        isDirty = action.path != null || it.isDirty
                    )
                }
            }

            is SettingsAction.OnPhotoCaptured -> {
                appStateHolder.setCameraActive(false)
                _state.update {
                    it.copy(
                        showCamera = false,
                        tmpPhotoPath = action.path ?: it.tmpPhotoPath,
                        isDirty = action.path != null || it.isDirty
                    )
                }
            }

            SettingsAction.OnCameraStart -> {
                appStateHolder.setCameraActive(true)
                _state.update { it.copy(showCamera = true) }
            }

            SettingsAction.OnSaveProfile -> {
                saveProfile()
            }

            is SettingsAction.OnExerciseRestChange -> {
                _state.update {
                    it.copy(exerciseRest = action.value, isSettingsDirty = true)
                }
            }

            is SettingsAction.OnCircuitRestChange -> {
                _state.update {
                    it.copy(circuitRest = action.value, isSettingsDirty = true)
                }
            }

            SettingsAction.OnSaveSettings -> {
                saveSettings()
            }
        }
    }

    private fun saveSettings() {
        viewModelScope.launch {
            val state = state.value
            val settings = parseRestSettings(
                exerciseRest = state.exerciseRest,
                circuitRest = state.circuitRest,
            )
            if (settings == null) {
                _events.send(SettingsEvent.ShowError(Res.string.settings_rest_error.asUiText()))
                return@launch
            }

            try {
                _state.update { it.copy(isSavingSettings = true) }
                repository.saveSettings(settings)
                _state.update { it.copy(isSettingsDirty = false) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Failed to save rest settings", e)
                showExceptionAsMessage(e)
            } finally {
                _state.update { it.copy(isSavingSettings = false) }
            }
        }
    }

    private fun processDeleteAllData() {
        viewModelScope.launch {
            val profilePhotoPath = state.value.photoPath
            try {
                _state.update { it.copy(isSaving = true) }
                workoutRepository.clearAllData()
                repository.clearAllSettings()
                if (profilePhotoPath != null) {
                    storageSupport.delete(profilePhotoPath)
                }
                storageSupport.cleanupTemporary()
                _state.update {
                    it.copy(
                        isSaving = false,
                        isDirty = false,
                        isSettingsDirty = false,
                        photoPath = null,
                        tmpPhotoPath = null,
                        name = "",
                        weightKg = "",
                        birthYear = "",
                        gender = Gender.UNSPECIFIED,
                        exerciseRest = Settings().exerciseRest.toString(),
                        circuitRest = Settings().circuitRest.toString(),
                    )
                }
                _events.send(
                    SettingsEvent.ShowMessage(Res.string.settings_delete_all_data_success.asUiText())
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _state.update { it.copy(isSaving = false) }
                Log.e(TAG, "Failed to delete all application data", e)
                showExceptionAsMessage(e)
            }
        }
    }

    private fun setLanguage(tag: String) {
        println("setLanguage to: $tag")
        // Używamy Dispatchers.Main.immediate, aby AppCompatDelegate
        // mógł natychmiastowo zareagować na zmianę konfiguracji.
        viewModelScope.launch(Dispatchers.Main.immediate) {
            try {
                _state.update { it.copy(isLoading = true) }
                repository.updateLanguage(tag)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Failed to update language", e)
                showExceptionAsMessage(e)
            } finally {
                _state.update { it.copy(isLoading = false) }
            }
        }
    }

    private suspend inline fun <T> withSaving(
        crossinline block: suspend () -> T
    ): T {
        return try {
            _state.update { it.copy(isSaving = true) }
            block()
        } finally {
            _state.update { it.copy(isSaving = false) }
        }
    }

    private fun saveProfile() {
        viewModelScope.launch {
            try {
                val s = state.value
                val currentYear = Clock.System.now()
                    .toLocalDateTime(TimeZoneContext.System.currentTimeZone())
                    .year
                val validated = when (
                    val result = validateProfileInput(
                        name = s.name,
                        weightKg = s.weightKg,
                        birthYear = s.birthYear,
                        currentYear = currentYear,
                    )
                ) {
                    is ProfileValidationResult.Invalid -> {
                        _events.send(SettingsEvent.ShowError(result.message))
                        return@launch
                    }

                    is ProfileValidationResult.Valid -> result
                }

                withSaving {
                    val finalPhoto = if (s.tmpPhotoPath != null) {
                        storageSupport.copyTmpToFinal(
                            fromPath = s.tmpPhotoPath,
                            toFilename = PROFILE_PHOTO_FILENAME
                        )
                    } else {
                        s.photoPath
                    }

                    val userProfile = UserProfile(
                        name = validated.name,
                        weightKg = validated.weightKg,
                        birthYear = validated.birthYear,
                        gender = s.gender,
                        photoPath = finalPhoto
                    )

                    repository.save(userProfile)
                    _state.update {
                        it.copy(isDirty = false)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Failed to save profile", e)
                showExceptionAsMessage(e)
            }
        }
    }

    private suspend fun showExceptionAsMessage(e: Throwable) {
        _events.send(
            SettingsEvent.ShowError(
                Res.string.error_during_processing.asUiText(exceptionToString(e))
            )
        )
    }

}

internal fun parseRestSettings(
    exerciseRest: String,
    circuitRest: String,
): Settings? {
    val exerciseRestSeconds = exerciseRest.toIntOrNull()
    val circuitRestSeconds = circuitRest.toIntOrNull()
    if (
        exerciseRestSeconds == null ||
        circuitRestSeconds == null ||
        exerciseRestSeconds < 0 ||
        circuitRestSeconds < 0
    ) {
        return null
    }
    return Settings(
        exerciseRest = exerciseRestSeconds,
        circuitRest = circuitRestSeconds,
    )
}

internal const val MIN_WEIGHT_KG = 20f
internal const val MAX_WEIGHT_KG = 500f
internal const val MIN_BIRTH_YEAR = 1900

internal sealed interface ProfileValidationResult {
    data class Valid(
        val name: String?,
        val weightKg: Float?,
        val birthYear: Int?,
    ) : ProfileValidationResult

    data class Invalid(
        val message: UiText,
    ) : ProfileValidationResult
}

internal fun SettingsUiState.withProfile(profile: UserProfile): SettingsUiState = copy(
    isLoading = false,
    name = profile.name.orEmpty(),
    weightKg = profile.weightKg?.toString() ?: "",
    birthYear = profile.birthYear?.toString() ?: "",
    gender = profile.gender ?: Gender.UNSPECIFIED,
    photoPath = profile.photoPath,
    tmpPhotoPath = null,
    isDirty = false,
)

internal fun validateProfileInput(
    name: String,
    weightKg: String,
    birthYear: String,
    currentYear: Int,
): ProfileValidationResult {
    val trimmedWeight = weightKg.trim()
    val parsedWeight = if (trimmedWeight.isEmpty()) {
        null
    } else {
        val value = trimmedWeight.replace(',', '.').toFloatOrNull()
        if (value == null || !value.isFinite() || value !in MIN_WEIGHT_KG..MAX_WEIGHT_KG) {
            return ProfileValidationResult.Invalid(
                Res.string.profile_error_invalid_weight.asUiText(
                    MIN_WEIGHT_KG.toInt(),
                    MAX_WEIGHT_KG.toInt(),
                )
            )
        }
        value
    }

    val trimmedBirthYear = birthYear.trim()
    val parsedBirthYear = if (trimmedBirthYear.isEmpty()) {
        null
    } else {
        val value = trimmedBirthYear.toIntOrNull()
        if (value == null || value !in MIN_BIRTH_YEAR..currentYear) {
            return ProfileValidationResult.Invalid(
                Res.string.profile_error_invalid_birth_year.asUiText(
                    MIN_BIRTH_YEAR,
                    currentYear,
                )
            )
        }
        value
    }

    return ProfileValidationResult.Valid(
        name = name.trim().ifBlank { null },
        weightKg = parsedWeight,
        birthYear = parsedBirthYear,
    )
}