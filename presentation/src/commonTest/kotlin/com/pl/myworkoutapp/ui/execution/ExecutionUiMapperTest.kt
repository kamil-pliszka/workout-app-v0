package com.pl.myworkoutapp.ui.execution

import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import com.pl.myworkoutapp.domain.model.workout.WorkoutSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class ExecutionUiMapperTest {

    @Test
    fun finishedState_usesCaloriesFromSessionRoundedToNearestKcal() {
        val finished = WorkoutSession(
            id = 1L,
            planId = null,
            workoutId = WorkoutId.Custom(1L),
            startTime = Instant.fromEpochMilliseconds(0),
            endTime = Instant.fromEpochMilliseconds(1),
            progress = 1f,
            completed = true,
            estimatedDuration = 60,
            estimatedCalories = 50,
            executionTime = 60.0,
            calories = 41.6,
            currentStepIndex = null,
            performedExercises = emptyList(),
        ).toFinishedUiState()

        assertEquals(42, finished.caloriesBurned)
    }
}
