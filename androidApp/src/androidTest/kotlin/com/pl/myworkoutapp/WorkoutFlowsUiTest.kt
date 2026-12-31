package com.pl.myworkoutapp

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import com.pl.myworkoutapp.domain.model.Difficulty
import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import com.pl.myworkoutapp.ui.common.UiImage
import com.pl.myworkoutapp.ui.common.UiText
import com.pl.myworkoutapp.ui.exercises.ExerciseEditorAction
import com.pl.myworkoutapp.ui.exercises.ExerciseEditorScreen
import com.pl.myworkoutapp.ui.exercises.ExerciseEditorUiState
import com.pl.myworkoutapp.ui.settings.SettingsAction
import com.pl.myworkoutapp.ui.settings.SettingsScreen
import com.pl.myworkoutapp.ui.settings.SettingsUiState
import com.pl.myworkoutapp.ui.theme.AppTheme
import com.pl.myworkoutapp.ui.workouts.WorkoutUiModel
import com.pl.myworkoutapp.ui.workouts.WorkoutWithExercisesUiModel
import com.pl.myworkoutapp.ui.workouts.details.WorkoutEditorEvent
import com.pl.myworkoutapp.ui.workouts.details.WorkoutDetailsMode
import com.pl.myworkoutapp.ui.workouts.details.WorkoutDetailsScreen
import com.pl.myworkoutapp.ui.workouts.details.WorkoutDetailsUiState
import com.pl.myworkoutapp.ui.workouts.details.WorkoutViewAction
import com.pl.myworkoutapp.ui.workouts.details.WorkoutViewSession
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class WorkoutFlowsUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun exerciseEditorSaveIsExposedAsAnAccessibleAction() {
        val actions = mutableListOf<ExerciseEditorAction>()
        composeRule.setContent {
            AppTheme {
                ExerciseEditorScreen(
                    state = ExerciseEditorUiState(),
                    onAction = { actions += it },
                )
            }
        }

        val saveButton = composeRule.onNode(hasText("Save") or hasText("Zapisz"))
        saveButton.assertIsDisplayed().assertHasClickAction()
        saveButton.performClick()

        composeRule.runOnIdle {
            assertTrue(actions.contains(ExerciseEditorAction.OnSaveAction))
        }
    }

    @Test
    fun settingsConfirmationDispatchesConfirmAction() {
        val actions = mutableListOf<SettingsAction>()
        composeRule.setContent {
            AppTheme {
                SettingsScreen(
                    state = SettingsUiState(showDeleteConfirm = true),
                    onAction = { actions += it },
                )
            }
        }

        val confirmButton = composeRule.onNode(hasText("Delete") or hasText("Usuń"))
        confirmButton.assertIsDisplayed().assertHasClickAction()
        confirmButton.performClick()

        composeRule.runOnIdle {
            assertEquals(SettingsAction.OnDeleteAllDataConfirm, actions.last())
        }
    }

    @Test
    fun startingWorkoutDispatchesStartAction() {
        val actions = mutableListOf<WorkoutViewAction>()
        val workout = WorkoutUiModel(
            workoutId = WorkoutId.Custom(3L),
            basedOn = null,
            name = UiText.DynamicString("Test workout"),
            desc = UiText.DynamicString("Description"),
            image = UiImage.Empty,
            isInProgress = false,
            difficulty = Difficulty.BEGINNER,
            themeColor = Color.Blue,
            durationText = UiText.DynamicString("10 min"),
            kcalText = UiText.DynamicString("100 kcal"),
        )
        composeRule.setContent {
            AppTheme {
                WorkoutDetailsScreen(
                    state = WorkoutDetailsUiState(
                        mode = WorkoutDetailsMode.View(
                            WorkoutViewSession(WorkoutWithExercisesUiModel(workout, emptyList())),
                        ),
                    ),
                    events = emptyFlow<WorkoutEditorEvent>(),
                    onViewAction = { actions += it },
                    onEditAction = {},
                    onCircuitEditorAction = {},
                )
            }
        }

        val startButton = composeRule.onNode(hasText("Start") or hasText("Uruchom"))
        startButton.assertIsDisplayed().assertHasClickAction()
        startButton.performClick()

        composeRule.runOnIdle {
            assertEquals(WorkoutViewAction.StartWorkout, actions.last())
        }
    }
}
