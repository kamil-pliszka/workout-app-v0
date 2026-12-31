package com.pl.myworkoutapp.ui.settings

import com.pl.myworkoutapp.ui.common.UiText

sealed interface SettingsEvent {
    data class ShowError(val text: UiText) : SettingsEvent
    data class ShowMessage(val text: UiText) : SettingsEvent
}
