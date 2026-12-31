package com.pl.myworkoutapp.domain.execution

import com.pl.myworkoutapp.domain.model.exercise.Exercise
import com.pl.myworkoutapp.domain.model.workout.Workout
import com.pl.myworkoutapp.domain.model.workout.WorkoutSession
import com.pl.myworkoutapp.domain.model.user.Settings

/**
 * Tworzy początkowy stan runtime'u ([WorkoutExecutionRuntime]) dla sesji treningowej:
 * buduje plan wykonania i ustawia odliczanie wstępne przed pierwszym krokiem.
 */
class WorkoutExecutionRuntimeFactory(
    private val planBuilder: ExecutionPlanBuilder
) {
    fun create(
        workout: Workout,
        exercises: Set<Exercise>, //resolved exercises
        session: WorkoutSession,
        weightKg: Double,
        settings: Settings = Settings(),
    ): WorkoutExecutionRuntime {
        val executionPlan = planBuilder.build(
            workout,
            exercises,
            settings,
        )
        return WorkoutExecutionRuntime(
            workout = workout,
            session = session,
            plan = executionPlan,
            state = when {
                else -> EntryState(
                    remainingSeconds = if (session.currentStepIndex != null) 5 else 10, //TODO - ustawienia usera/konfiguracja
                    startStepIndex = session.currentStepIndex ?: 0
                )
            },
            weightKg = weightKg,
            progress = session.progress,
        )
    }
}
