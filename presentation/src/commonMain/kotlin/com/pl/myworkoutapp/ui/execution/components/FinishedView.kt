package com.pl.myworkoutapp.ui.execution.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pl.myworkoutapp.ui.common.asUiText
import com.pl.myworkoutapp.ui.execution.WorkoutExecutionAction
import com.pl.myworkoutapp.ui.execution.WorkoutExecutionUiState
import com.pl.myworkoutapp.ui.theme.AppTheme
import myworkoutapplication.presentation.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun FinishedView(
    state: WorkoutExecutionUiState.Finished,
    onAction: (WorkoutExecutionAction) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column {
            LinearProgressIndicator(
                progress = { 1f },
                modifier = Modifier.fillMaxWidth().height(4.dp)
            )
            Text(state.title.asString())
            Text(stringResource(Res.string.execution_calories_burned, state.caloriesBurned))

            Button(
                onClick = {
                    onAction(
                        WorkoutExecutionAction.OnExit
                    )
                }
            ) {
                Text(stringResource(Res.string.btn_close))
            }
        }
    }
}

@Preview
@Composable
private fun FinishedViewPreview() {
    AppTheme {
        FinishedView(
            state = WorkoutExecutionUiState.Finished(
                title = "Workout complete!".asUiText(),
                caloriesBurned = 0,
            ),
            onAction = { }
        )
    }
}