package com.pl.myworkoutapp.domain

import com.pl.myworkoutapp.domain.model.user.UserProfile
import com.pl.myworkoutapp.domain.model.user.Settings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

interface AppSettingRepository {
    val languageFlow: Flow<String>

    val userProfileFlow: Flow<UserProfile>
    val weightFlow: Flow<Double>
    val settingsFlow: Flow<Settings>

    suspend fun getLanguageOnce(): String

    suspend fun updateLanguage(language: String)

    suspend fun save(userProfile: UserProfile)
    suspend fun saveSettings(settings: Settings)
    suspend fun clearAllSettings()
}