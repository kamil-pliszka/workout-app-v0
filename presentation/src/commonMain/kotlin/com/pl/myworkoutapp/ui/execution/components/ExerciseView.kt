package com.pl.myworkoutapp.ui.execution.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.asExerciseId
import com.pl.myworkoutapp.ui.common.asUiImage
import com.pl.myworkoutapp.ui.common.asUiText
import com.pl.myworkoutapp.ui.components.UiImageComponent
import com.pl.myworkoutapp.ui.execution.*
import com.pl.myworkoutapp.ui.theme.AppTheme
import com.pl.myworkoutapp.ui.theme.EurostileExt
import myworkoutapplication.presentation.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun ExerciseView(
    state: WorkoutExecutionUiState.Exercise,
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
            UiImageComponent(
                modifier = Modifier.fillMaxWidth().height(220.dp),
                contentDescription = state.currentExercise.title.asString(),
                image = state.currentExercise.image,
                contentScale = ContentScale.Fit,
            )
            Text(state.title.asString())
            Text(state.currentExercise.title.asString())
            when(state.target) {
                is UiExerciseTarget.Distance -> {
                    Text(stringResource(Res.string.execution_distance, state.target.meters))
                }
                is UiExerciseTarget.Duration -> {
                    Text(
                        text = stringResource(Res.string.execution_time, state.target.remainingSeconds),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = EurostileExt,
                        fontSize = 32.sp,
                    )
                }
                is UiExerciseTarget.Reps -> {
                    Text(stringResource(Res.string.execution_repetitions, state.target.reps))
                }
            }

            state.nextExercise?.let {
                Text(stringResource(Res.string.execution_next_exercise, it.title.asString()))
            }

            Row {

                Button(
                    onClick = {
                        onAction(
                            WorkoutExecutionAction.FinishExerciseClicked
                        )
                    }
                ) {
                    Text(stringResource(Res.string.execution_finish_exercise))
                }

                Button(
                    onClick = {
                        onAction(
                            WorkoutExecutionAction.PauseClicked
                        )
                    }
                ) {
                    Text(stringResource(Res.string.execution_pause))
                }

                Button(
                    onClick = {
                        onAction(
                            WorkoutExecutionAction.SkipClicked
                        )
                    }
                ) {
                    Text(stringResource(Res.string.execution_skip))
                }
            }
        }
    }
}


@Preview
@Composable
private fun ExerciseViewPreviewReps() {
    AppTheme {
        ExerciseView(
            state = WorkoutExecutionUiState.Exercise(
                title = "ExerciseView".asUiText(),
                nextExercise = UiExercise(
                    exerciseId = BuiltInExerciseId.DEAD_BUG.asExerciseId(),
                    title = "Super ćwiczenie".asUiText(),
                    image = Res.drawable.ic_squat.asUiImage(),
                    quantityLabel = "123".asUiText(),
                ),
                progress = 0.31f,
                currentExercise = UiExercise(
                    exerciseId = BuiltInExerciseId.PUSH_UP_HOLD.asExerciseId(),
                    title = "Pompujesz".asUiText(),
                    image = Res.drawable.ic_push_up.asUiImage(),
                    quantityLabel = "37 albo i lepiej".asUiText(),
                ),
                target = UiExerciseTarget.Reps(31),
                canPause = true,
                canSkip = true,
            ),
            onAction = { }
        )
    }
}