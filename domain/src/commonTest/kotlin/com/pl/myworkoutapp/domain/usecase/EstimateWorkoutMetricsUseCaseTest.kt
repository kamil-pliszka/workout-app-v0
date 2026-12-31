package com.pl.myworkoutapp.domain.usecase

import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseRegistry
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.exercise.asExerciseId
import com.pl.myworkoutapp.domain.model.workout.Circuit
import com.pl.myworkoutapp.domain.model.workout.CircuitStructure
import com.pl.myworkoutapp.domain.model.workout.Phase
import com.pl.myworkoutapp.domain.model.workout.WorkoutExercise
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EstimateWorkoutMetricsUseCaseTest {

    private val useCase = EstimateWorkoutMetricsUseCase()
    private val pushUp = BuiltInExerciseRegistry.get(BuiltInExerciseId.PUSH_UP)

    @Test
    fun exerciseDuration_usesWorkoutQuantityType() {
        val metrics = useCase.execute(
            items = listOf(
                WorkoutExercise(pushUp.id, Quantity(QuantityType.DURATION, 12)),
            ),
            exercises = setOf(pushUp),
        )

        assertEquals(12, metrics.durationSeconds)
        assertEquals(7.0 * 12 / 3600, metrics.baseKcalPerKg, 0.000001)
    }

    @Test
    fun distanceWithZeroSpeed_isRejected() {
        val running = BuiltInExerciseRegistry.get(BuiltInExerciseId.RUNNING)
            .copy(metersPerSecond = 0.0)

        assertFailsWith<IllegalArgumentException> {
            useCase.execute(
                items = listOf(
                    WorkoutExercise(running.id, Quantity(QuantityType.DISTANCE, 1000)),
                ),
                exercises = setOf(running),
            )
        }
    }

    @Test
    fun emomCalories_countPlannedWorkEachMinuteAndExcludeRest() {
        val circuit = Circuit(
            phase = Phase.MAIN,
            structure = CircuitStructure.EMOM(minutes = 2),
            items = listOf(
                WorkoutExercise(pushUp.id, Quantity(QuantityType.REPS, 10)),
            ),
        )

        val metrics = useCase.execute(listOf(circuit), setOf(pushUp))

        assertEquals(120, metrics.durationSeconds)
        assertEquals(7.0 * 30 * 2 / 3600, metrics.baseKcalPerKg, 0.000001)
    }

    @Test
    fun tabataCalories_excludeRestIntervals() {
        val circuit = Circuit(
            phase = Phase.MAIN,
            structure = CircuitStructure.Tabata(rounds = 2, workSec = 20, restSec = 10),
            items = listOf(
                WorkoutExercise(pushUp.id, Quantity(QuantityType.REPS, 10)),
            ),
        )

        val metrics = useCase.execute(listOf(circuit), setOf(pushUp))

        assertEquals(60, metrics.durationSeconds)
        assertEquals(10.0 * 40 / 3600, metrics.baseKcalPerKg, 0.000001)
    }
}
