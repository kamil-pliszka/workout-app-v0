package com.pl.myworkoutapp.domain.usecase

import com.pl.myworkoutapp.domain.AppSettingRepository
import com.pl.myworkoutapp.domain.ExerciseDescriptionProvider
import com.pl.myworkoutapp.domain.WorkoutRepository
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExercise
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.CustomExercise
import com.pl.myworkoutapp.domain.model.exercise.Exercise
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.toBuiltInExerciseId

data class ExerciseWithMarkdown(
    val exercise: Exercise,
    val descriptionMarkdown: String?,
)

class GetExerciseInfoUseCase(
    private val repository: WorkoutRepository,
    private val descriptionProvider: ExerciseDescriptionProvider,
    private val appSettingRepository: AppSettingRepository,
) {
    suspend fun execute(exerciseId: ExerciseId, languageTag: String? = null): ExerciseWithMarkdown {
        val exercise: Exercise = repository.getExercise(exerciseId)
        val descExerciseId: BuiltInExerciseId? = when (exercise) {
            is BuiltInExercise -> exercise.id.toBuiltInExerciseId()
            is CustomExercise -> exercise.basedOn?.toBuiltInExerciseId()
        }
        val lang = languageTag ?: appSettingRepository.getLanguageOnce()
        val descMarkdown = descExerciseId?.let { id ->
            descriptionProvider.loadDescription(
                exerciseId = id,
                languageTag = lang
            )
        }

        return ExerciseWithMarkdown(
            exercise = exercise,
            descriptionMarkdown = descMarkdown
        )
    }
}
