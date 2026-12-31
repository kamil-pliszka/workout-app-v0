package com.pl.myworkoutapp.ui.execution.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.asExerciseId
import com.pl.myworkoutapp.ui.common.asUiImage
import com.pl.myworkoutapp.ui.common.asUiText
import com.pl.myworkoutapp.ui.execution.*
import com.pl.myworkoutapp.ui.theme.AppTheme
import myworkoutapplication.presentation.generated.resources.*
import org.jetbrains.compose.resources.stringResource


@Composable
fun EntryView(
    state: WorkoutExecutionUiState.Entry,
    onAction: (WorkoutExecutionAction) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {

        Column {
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxWidth().height(4.dp)
            )
            Text(state.title.asString())
            Text(stringResource(Res.string.execution_starts_in, state.remainingSeconds))

            state.nextExercise?.let {
                Text(stringResource(Res.string.execution_next_exercise, it.title.asString()))
            }

            Button(
                onClick = {
                    onAction(WorkoutExecutionAction.SkipClicked)
                }
            ) {
                Text(stringResource(Res.string.execution_start_now))
            }

            Button(
                onClick = {
                    onAction(WorkoutExecutionAction.PauseClicked)
                }
            ) {
                Text(stringResource(Res.string.execution_pause))
            }
        }
    }
}


@Preview
@Composable
private fun EntryViewPreview() {
    AppTheme {
        EntryView(
            state = WorkoutExecutionUiState.Entry(
                title = "EntryView".asUiText(),
                nextExercise = UiExercise(
                    exerciseId = BuiltInExerciseId.V_HOLD.asExerciseId(),
                    title = "Super ćwiczenie".asUiText(),
                    image = Res.drawable.ic_squat.asUiImage(),
                    quantityLabel = "123".asUiText(),
                    ),
                progress = 0.31f,
                remainingSeconds = 7,
                canPause = true,
                canSkip = true
            ),
            onAction = { }
        )
    }
}