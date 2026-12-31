package com.pl.myworkoutapp.ui.execution.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.asExerciseId
import com.pl.myworkoutapp.ui.common.asUiImage
import com.pl.myworkoutapp.ui.common.asUiText
import com.pl.myworkoutapp.ui.execution.*
import com.pl.myworkoutapp.ui.theme.AppTheme
import com.pl.myworkoutapp.ui.theme.EurostileExt
import myworkoutapplication.presentation.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun RestView(
    state: WorkoutExecutionUiState.Rest,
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

            Text(
                text = stringResource(Res.string.execution_time, state.remainingSeconds),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = EurostileExt,
                fontSize = 32.sp,
            )

            state.nextExercise?.let {
                Text(stringResource(Res.string.execution_next_exercise, it.title.asString()))
            }

            Button(
                onClick = {
                    onAction(WorkoutExecutionAction.SkipClicked)
                }
            ) {
                Text(stringResource(Res.string.execution_skip_rest))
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
private fun RestViewPreview() {
    AppTheme {
        RestView(
            state = WorkoutExecutionUiState.Rest(
                title = "RestView".asUiText(),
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