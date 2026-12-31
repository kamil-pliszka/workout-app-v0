package com.pl.myworkoutapp.ui.exercises

import com.pl.myworkoutapp.domain.model.exercise.Equipment
import com.pl.myworkoutapp.domain.model.exercise.ExerciseType
import com.pl.myworkoutapp.domain.model.exercise.MuscleGroup
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExerciseEditorValidationTest {

    @Test
    fun distance_withBlankMetersPerSecond_setsErrorOnMetersPerSecondField() {
        val state = validDistanceState(metersPerSecond = "")

        val result = validateExerciseEditorState(state)

        assertFalse(result.isValid)
        assertEquals("Invalid MetersPerSecond", result.errors[ExeEditorField.METERS_PER_SECOND])
        assertNull(result.errors[ExeEditorField.SECONDS_PER_REP])
    }

    @Test
    fun distance_withNonPositiveMetersPerSecond_setsErrorOnMetersPerSecondField() {
        listOf("0", "0.0", "-1.5", "abc", "NaN").forEach { value ->
            val result = validateExerciseEditorState(validDistanceState(metersPerSecond = value))

            assertFalse(result.isValid, "Expected invalid for value=$value")
            assertEquals(
                "Invalid MetersPerSecond",
                result.errors[ExeEditorField.METERS_PER_SECOND],
                "Wrong error for value=$value"
            )
            assertNull(result.errors[ExeEditorField.SECONDS_PER_REP])
        }
    }

    @Test
    fun distance_withTooBigMetersPerSecond_setsErrorOnMetersPerSecondField() {
        val result = validateExerciseEditorState(validDistanceState(metersPerSecond = "30.1"))

        assertFalse(result.isValid)
        assertEquals("MetersPerSecond too big", result.errors[ExeEditorField.METERS_PER_SECOND])
        assertNull(result.errors[ExeEditorField.SECONDS_PER_REP])
    }

    @Test
    fun distance_withValidMetersPerSecond_hasNoMetersPerSecondError() {
        val result = validateExerciseEditorState(validDistanceState(metersPerSecond = "2.8"))

        assertTrue(result.isValid)
        assertTrue(result.errors.isEmpty())
    }

    private fun validDistanceState(metersPerSecond: String) = ExerciseEditorUiState(
        exercise = ExerciseEditorUiModel(
            name = "Running",
            imagePath = "/tmp/run.jpg",
            quantityType = QuantityType.DISTANCE,
            defaultQuantityValue = "100",
            muscle = MuscleGroup.LEGS,
            exerciseType = ExerciseType.CARDIO,
            equipment = Equipment.BODYWEIGHT,
            met = "8.0",
            metersPerSecond = metersPerSecond,
        )
    )
}
