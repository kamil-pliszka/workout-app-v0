package com.pl.myworkoutapp.domain

import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId

interface ExerciseDescriptionProvider {
    suspend fun loadDescription(exerciseId: BuiltInExerciseId, languageTag: String): String?
}
