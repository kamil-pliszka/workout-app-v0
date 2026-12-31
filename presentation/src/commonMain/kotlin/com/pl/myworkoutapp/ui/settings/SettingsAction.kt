package com.pl.myworkoutapp.ui.settings

sealed interface SettingsAction {
    object OnLanguageClick : SettingsAction
    object OnDeleteAllDataClick : SettingsAction
    object OnDeleteAllDataCancel : SettingsAction
    object OnDeleteAllDataConfirm : SettingsAction
    object OnLanguageDismiss : SettingsAction
    data class OnLanguageChoose(val lang: String) : SettingsAction

    data class OnImagePicked(val path: String?) : SettingsAction
    data class OnPhotoCaptured(val path: String?) : SettingsAction
    object OnCameraStart : SettingsAction
    object OnSaveProfile : SettingsAction
    data class OnExerciseRestChange(val value: String) : SettingsAction
    data class OnCircuitRestChange(val value: String) : SettingsAction
    object OnSaveSettings : SettingsAction
//    data class NavToWorkout(val workoutId: String) : WorkoutsAction
}