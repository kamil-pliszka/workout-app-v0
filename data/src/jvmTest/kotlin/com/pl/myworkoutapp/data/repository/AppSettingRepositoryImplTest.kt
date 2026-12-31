package com.pl.myworkoutapp.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.pl.myworkoutapp.domain.model.user.Settings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class AppSettingRepositoryImplTest {

    @Test
    fun settingsFlow_defaultsAndPersistsBothRestValues() = runBlocking {
        val repository = AppSettingRepositoryImpl(InMemoryPreferencesDataStore())

        val defaults = repository.settingsFlow.first()
        assertEquals(30, defaults.exerciseRest)
        assertEquals(60, defaults.circuitRest)

        repository.saveSettings(Settings(exerciseRest = 12, circuitRest = 45))

        val saved = repository.settingsFlow.first()
        assertEquals(12, saved.exerciseRest)
        assertEquals(45, saved.circuitRest)
    }

    @Test
    fun clearAllSettings_restoresDefaults() = runBlocking {
        val repository = AppSettingRepositoryImpl(InMemoryPreferencesDataStore())
        repository.saveSettings(Settings(exerciseRest = 5, circuitRest = 10))

        repository.clearAllSettings()

        val settings = repository.settingsFlow.first()
        assertEquals(30, settings.exerciseRest)
        assertEquals(60, settings.circuitRest)
    }

    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val preferences = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = preferences

        override suspend fun updateData(
            transform: suspend (Preferences) -> Preferences,
        ): Preferences {
            return transform(preferences.value).also { preferences.value = it }
        }
    }
}
