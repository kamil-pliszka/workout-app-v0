package com.pl.myworkoutapp.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import com.pl.myworkoutapp.core.getSystemLanguage
import com.pl.myworkoutapp.domain.AppSettingRepository
import com.pl.myworkoutapp.domain.model.user.Gender
import com.pl.myworkoutapp.domain.model.user.Settings
import com.pl.myworkoutapp.domain.model.user.UserProfile
import kotlinx.coroutines.flow.*

class AppSettingRepositoryImpl(
    //private val dataStoreProvider: DataStoreProvider
    private val dataStore: DataStore<Preferences>
) : AppSettingRepository {

    companion object {
        private val LANG_KEY = stringPreferencesKey("app_language")
        private val PHOTO_KEY = stringPreferencesKey("user_photo_path")
        private val NAME_KEY = stringPreferencesKey("user_name")
        private val WEIGHT_KEY = floatPreferencesKey("user_weight")
        private val BIRTH_YEAR_KEY = intPreferencesKey("user_birth_year")
        private val GENDER_KEY = stringPreferencesKey("user_gender")
        private val EXERCISE_REST_KEY = intPreferencesKey("exercise_rest")
        private val CIRCUIT_REST_KEY = intPreferencesKey("circuit_rest")
    }

    override val languageFlow: Flow<String> =
        dataStore.data
            .map { it[LANG_KEY] ?: getSystemLanguage() }
            .distinctUntilChanged()

    override val userProfileFlow: Flow<UserProfile> =
        dataStore.data.map { prefs ->
            UserProfile(
                name = prefs[NAME_KEY],
                weightKg = prefs[WEIGHT_KEY],
                birthYear = prefs[BIRTH_YEAR_KEY],
                gender = Gender.entries.firstOrNull { it.name == prefs[GENDER_KEY] },
                photoPath = prefs[PHOTO_KEY]
            )
        }.distinctUntilChanged() //UserProfile jest data class

    override val weightFlow: Flow<Double> =
        userProfileFlow.map { it.weightKg?.toDouble() ?: 100.0 }.distinctUntilChanged()

    override val settingsFlow: Flow<Settings> =
        dataStore.data
            .map { prefs ->
                Settings(
                    langTag = prefs[LANG_KEY],
                    exerciseRest = prefs[EXERCISE_REST_KEY] ?: Settings().exerciseRest,
                    circuitRest = prefs[CIRCUIT_REST_KEY] ?: Settings().circuitRest,
                )
            }
            .distinctUntilChanged()


    //override suspend fun getLanguageOnce(): String = languageFlow.first()
    override suspend fun getLanguageOnce(): String =
        dataStore.data
            .map { it[LANG_KEY] ?: getSystemLanguage() }
            .first()

    override suspend fun updateLanguage(language: String) {
        dataStore.edit { prefs ->
            prefs[LANG_KEY] = language
        }
    }

    private fun <T> MutablePreferences.setOrRemove(
        key: Preferences.Key<T>,
        value: T?
    ) {
        if (value != null) this[key] = value else remove(key)
    }

    override suspend fun save(userProfile: UserProfile) {
        dataStore.edit { prefs ->
            prefs.setOrRemove(PHOTO_KEY, userProfile.photoPath)
            prefs.setOrRemove(NAME_KEY, userProfile.name)
            prefs.setOrRemove(WEIGHT_KEY, userProfile.weightKg)
            prefs.setOrRemove(BIRTH_YEAR_KEY, userProfile.birthYear)
            prefs.setOrRemove(GENDER_KEY, userProfile.gender?.name)
        }
    }

    override suspend fun saveSettings(settings: Settings) {
        dataStore.edit { prefs ->
            prefs[EXERCISE_REST_KEY] = settings.exerciseRest
            prefs[CIRCUIT_REST_KEY] = settings.circuitRest
        }
    }

    //usuwa WSZYSTKIE klucze
    override suspend fun clearAllSettings() {
        dataStore.edit { prefs ->
            prefs.clear() // usuwa wszystkie klucze zapisane w DataStore
        }
    }

}
