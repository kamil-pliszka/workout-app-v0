package com.pl.myworkoutapp.domain.execution

import com.pl.myworkoutapp.domain.model.Difficulty
import com.pl.myworkoutapp.domain.model.exercise.CustomExercise
import com.pl.myworkoutapp.domain.model.exercise.Equipment
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.ExerciseType
import com.pl.myworkoutapp.domain.model.exercise.MuscleGroup
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.workout.Circuit
import com.pl.myworkoutapp.domain.model.workout.CircuitStructure
import com.pl.myworkoutapp.domain.model.workout.CustomWorkout
import com.pl.myworkoutapp.domain.model.workout.Phase
import com.pl.myworkoutapp.domain.model.workout.WorkoutExercise
import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import com.pl.myworkoutapp.domain.model.user.Settings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ExecutionPlanBuilderTest {

    private val firstExercise = exercise(1L)
    private val secondExercise = exercise(2L)
    private val thirdExercise = exercise(3L)
    private val builder = ExecutionPlanBuilder()

    @Test
    fun standardRounds_repeatItemsAndRestAcrossCircuitBoundary() {
        val circuit = Circuit(
            phase = Phase.MAIN,
            structure = CircuitStructure.Standard(rounds = 2),
            items = listOf(
                WorkoutExercise(firstExercise.id, Quantity(QuantityType.REPS, 10)),
                WorkoutExercise(secondExercise.id, Quantity(QuantityType.REPS, 8)),
            ),
        )

        val plan = builder.build(
            workout(items = listOf(circuit, WorkoutExercise(thirdExercise.id, Quantity(QuantityType.REPS, 6)))),
            exercises = setOf(firstExercise, secondExercise, thirdExercise),
        )

        assertEquals(
            listOf(
                ExecutionStep.ExerciseStep(firstExercise, Quantity(QuantityType.REPS, 10)),
                ExecutionStep.RestStep(30),
                ExecutionStep.ExerciseStep(secondExercise, Quantity(QuantityType.REPS, 8)),
                ExecutionStep.RestStep(60),
                ExecutionStep.ExerciseStep(firstExercise, Quantity(QuantityType.REPS, 10)),
                ExecutionStep.RestStep(30),
                ExecutionStep.ExerciseStep(secondExercise, Quantity(QuantityType.REPS, 8)),
                ExecutionStep.RestStep(60),
                ExecutionStep.ExerciseStep(thirdExercise, Quantity(QuantityType.REPS, 6)),
            ),
            plan.steps,
        )
    }

    @Test
    fun customSettings_distinguishExerciseAndCircuitRest() {
        val circuit = Circuit(
            phase = Phase.MAIN,
            structure = CircuitStructure.Standard(rounds = 2),
            items = listOf(
                WorkoutExercise(firstExercise.id, Quantity(QuantityType.REPS, 10)),
                WorkoutExercise(secondExercise.id, Quantity(QuantityType.REPS, 8)),
            ),
        )

        val plan = builder.build(
            workout(items = listOf(circuit)),
            exercises = setOf(firstExercise, secondExercise),
            settings = Settings(exerciseRest = 12, circuitRest = 45),
        )

        assertEquals(
            listOf(
                ExecutionStep.ExerciseStep(firstExercise, Quantity(QuantityType.REPS, 10)),
                ExecutionStep.RestStep(12),
                ExecutionStep.ExerciseStep(secondExercise, Quantity(QuantityType.REPS, 8)),
                ExecutionStep.RestStep(45),
                ExecutionStep.ExerciseStep(firstExercise, Quantity(QuantityType.REPS, 10)),
                ExecutionStep.RestStep(12),
                ExecutionStep.ExerciseStep(secondExercise, Quantity(QuantityType.REPS, 8)),
            ),
            plan.steps,
        )
    }

    @Test
    fun timedStructures_expandToTheirRuntimeIntervals() {
        val emom = Circuit(
            phase = Phase.MAIN,
            structure = CircuitStructure.EMOM(minutes = 2),
            items = listOf(WorkoutExercise(firstExercise.id, Quantity(QuantityType.REPS, 10))),
        )
        val amrap = Circuit(
            phase = Phase.MAIN,
            structure = CircuitStructure.AMRAP(minutes = 1),
            items = listOf(
                WorkoutExercise(firstExercise.id, Quantity(QuantityType.REPS, 10)),
                WorkoutExercise(secondExercise.id, Quantity(QuantityType.REPS, 8)),
            ),
        )
        val tabata = Circuit(
            phase = Phase.MAIN,
            structure = CircuitStructure.Tabata(rounds = 2, workSec = 20, restSec = 10),
            items = listOf(WorkoutExercise(firstExercise.id, Quantity(QuantityType.REPS, 10))),
        )

        val emomPlan = builder.build(workout(listOf(emom)), setOf(firstExercise))
        val emomExercise = assertIs<ExecutionStep.ExerciseStep>(emomPlan.steps[0])
        assertEquals(60, emomExercise.intervalSeconds)
        assertEquals(ExecutionStep.RestStep(durationSeconds = 0, intervalSeconds = 60), emomPlan.steps[1])
        assertEquals(60, (emomPlan.steps[2] as ExecutionStep.ExerciseStep).intervalSeconds)

        val amrapPlan = builder.build(workout(listOf(amrap)), setOf(firstExercise, secondExercise))
        assertEquals(listOf(AmrapLoop(0, 2, 60)), amrapPlan.amrapLoops)
        assertEquals(ExecutionStep.RestStep(30), amrapPlan.steps[1])

        val tabataPlan = builder.build(workout(listOf(tabata)), setOf(firstExercise))
        assertEquals(Quantity(QuantityType.DURATION, 20), (tabataPlan.steps[0] as ExecutionStep.ExerciseStep).quantity)
        assertEquals(ExecutionStep.RestStep(10), tabataPlan.steps[1])
        assertEquals(Quantity(QuantityType.DURATION, 20), (tabataPlan.steps[2] as ExecutionStep.ExerciseStep).quantity)
    }

    private fun workout(items: List<com.pl.myworkoutapp.domain.model.workout.WorkoutItem>) = CustomWorkout(
        id = WorkoutId.Custom(1L),
        name = "Test Workout",
        description = null,
        imageUri = null,
        basedOn = null,
        difficulty = Difficulty.BEGINNER,
        items = items,
        estimatedDuration = 60,
        baseKcalPerKg = 1.0,
    )

    private fun exercise(id: Long) = CustomExercise(
        id = ExerciseId.Custom(id),
        name = "Exercise $id",
        description = null,
        imageUri = null,
        basedOn = null,
        muscle = MuscleGroup.CORE,
        exerciseType = ExerciseType.STRENGTH,
        equipment = Equipment.BODYWEIGHT,
        met = 5.0,
        quantityType = QuantityType.REPS,
        defaultQuantityValue = 10,
        secondsPerRep = 1.0,
    )
}
