package com.pl.myworkoutapp.data.provider

import com.pl.myworkoutapp.domain.ExerciseDescriptionProvider
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import myworkoutapplication.data.generated.resources.Res
import org.jetbrains.compose.resources.MissingResourceException

class ResourceExerciseDescriptionProvider : ExerciseDescriptionProvider {
    private val cache = mutableMapOf<String, String?>()

    override suspend fun loadDescription(
        exerciseId: BuiltInExerciseId,
        languageTag: String
    ): String? {
        val resId = exerciseId.name.lowercase()
        val key = "$resId-$languageTag"
        return cache.getOrPut(key) {
            loadDescriptionFromResources("exercises", resId, languageTag)
        }
    }

    private suspend fun loadDescriptionFromResources(
        typeDir: String,
        resId: String,
        lang: String,
        fallbackLang: String = "en"
    ): String? {
        val primaryPath = "files/$typeDir/$resId/$lang.md"

        readOrNull(primaryPath)?.let { return it }

        if (lang != fallbackLang) {
            val fallbackPath = "files/$typeDir/$resId/$fallbackLang.md"
            readOrNull(fallbackPath)?.let { return it }
        }

        return null
    }

    private suspend fun readOrNull(path: String): String? {
        return try {
            Res.readBytes(path).decodeToString()
        } catch (_: MissingResourceException) {
            null
        }
    }
}
