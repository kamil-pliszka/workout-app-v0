package com.pl.myworkoutapp.domain.execution

import com.pl.myworkoutapp.domain.model.exercise.Exercise
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.workout.Circuit
import com.pl.myworkoutapp.domain.model.workout.CircuitStructure
import com.pl.myworkoutapp.domain.model.workout.Workout
import com.pl.myworkoutapp.domain.model.workout.WorkoutExercise
import com.pl.myworkoutapp.domain.model.workout.WorkoutItem
import com.pl.myworkoutapp.domain.model.user.Settings

class ExecutionPlanBuilder {

    fun build(
        workout: Workout,
        exercises: Set<Exercise>,
        settings: Settings = Settings(),
    ): ExecutionPlan {
        val fragment = expandItems(
            items = workout.items,
            exercisesMap = exercises.associateBy { it.id },
            settings = settings,
        )
        return ExecutionPlan(
            steps = fragment.steps,
            amrapLoops = fragment.amrapLoops,
        )
    }

    private fun expandItems(
        items: List<WorkoutItem>,
        exercisesMap: Map<ExerciseId, Exercise>,
        settings: Settings,
    ): PlanFragment {
        val result = PlanFragment()
        var previousWasCircuit = false
        items.forEach { item ->
            val restDurationSeconds =
                if (item is Circuit || previousWasCircuit) settings.circuitRest else settings.exerciseRest
            appendFragment(
                target = result,
                source = expandItem(item, exercisesMap, settings),
                addRestBetweenExercises = true,
                restDurationSeconds = restDurationSeconds,
            )
            previousWasCircuit = item is Circuit
        }
        return result
    }

    private fun expandItem(
        item: WorkoutItem,
        exercisesMap: Map<ExerciseId, Exercise>,
        settings: Settings,
    ): PlanFragment = when (item) {
        is WorkoutExercise -> PlanFragment(
            steps = listOf(
                ExecutionStep.ExerciseStep(
                    exercise = exercisesMap.getValue(item.exerciseId),
                    quantity = item.quantity,
                )
            )
        )
        is Circuit -> expandCircuit(item, exercisesMap, settings)
    }

    private fun expandCircuit(
        circuit: Circuit,
        exercisesMap: Map<ExerciseId, Exercise>,
        settings: Settings,
    ): PlanFragment {
        require(circuit.items.isNotEmpty()) { "Circuits must contain at least one item." }
        return when (val structure = circuit.structure) {
            is CircuitStructure.Standard -> {
                require(structure.rounds > 0) { "Standard circuits must have at least one round." }
                val result = PlanFragment()
                repeat(structure.rounds) {
                    appendFragment(
                        target = result,
                        source = expandItems(circuit.items, exercisesMap, settings),
                        addRestBetweenExercises = true,
                        restDurationSeconds =
                            if (result.steps.isEmpty()) settings.exerciseRest else settings.circuitRest,
                    )
                }
                result
            }
            is CircuitStructure.Tabata -> {
                require(structure.rounds > 0) { "Tabata circuits must have at least one round." }
                require(structure.workSec > 0) { "Tabata workSec must be greater than zero." }
                require(structure.restSec >= 0) { "Tabata restSec cannot be negative." }
                val exercises = circuit.items.map { item ->
                    require(item is WorkoutExercise) { "Tabata circuits can only contain exercises." }
                    exerciseStep(item, exercisesMap).copy(
                        quantity = Quantity(QuantityType.DURATION, structure.workSec)
                    )
                }
                val result = PlanFragment()
                repeat(structure.rounds) { round ->
                    exercises.forEachIndexed { index, step ->
                        result.steps += step
                        val hasMoreIntervals =
                            round < structure.rounds - 1 || index < exercises.lastIndex
                        if (hasMoreIntervals) {
                            result.steps += ExecutionStep.RestStep(structure.restSec)
                        }
                    }
                }
                result
            }
            is CircuitStructure.EMOM -> {
                require(structure.minutes > 0) { "EMOM circuits must have at least one minute." }
                val item = circuit.items.singleOrNull() as? WorkoutExercise
                require(item != null) { "EMOM circuits must contain exactly one exercise." }
                val exercise = exerciseStep(item, exercisesMap).copy(intervalSeconds = 60)
                val result = PlanFragment()
                repeat(structure.minutes) { minute ->
                    result.steps += exercise
                    if (minute < structure.minutes - 1) {
                        result.steps += ExecutionStep.RestStep(
                            durationSeconds = 0,
                            intervalSeconds = 60,
                        )
                    }
                }
                result
            }
            is CircuitStructure.AMRAP -> {
                require(structure.minutes > 0) { "AMRAP circuits must have a positive time limit." }
                require(structure.minutes <= Int.MAX_VALUE / 60) {
                    "AMRAP time limit is too large."
                }
                val bodyWithSettings = expandItems(circuit.items, exercisesMap, settings)
                bodyWithSettings.amrapLoops += AmrapLoop(
                    startStepIndex = 0,
                    endStepIndex = bodyWithSettings.steps.lastIndex,
                    durationSeconds = structure.minutes * 60,
                )
                bodyWithSettings
            }
        }
    }

    private fun exerciseStep(
        item: WorkoutExercise,
        exercisesMap: Map<ExerciseId, Exercise>,
    ) = ExecutionStep.ExerciseStep(
        exercise = exercisesMap.getValue(item.exerciseId),
        quantity = item.quantity,
    )

    private fun appendFragment(
        target: PlanFragment,
        source: PlanFragment,
        addRestBetweenExercises: Boolean,
        restDurationSeconds: Int,
    ) {
        if (
            addRestBetweenExercises &&
            target.steps.lastOrNull() is ExecutionStep.ExerciseStep &&
            source.steps.firstOrNull() is ExecutionStep.ExerciseStep
        ) {
            target.steps += ExecutionStep.RestStep(durationSeconds = restDurationSeconds)
        }
        val offset = target.steps.size
        target.steps += source.steps
        target.amrapLoops += source.amrapLoops.map { loop ->
            loop.copy(
                startStepIndex = loop.startStepIndex + offset,
                endStepIndex = loop.endStepIndex + offset,
            )
        }
    }

    private class PlanFragment(
        val steps: MutableList<ExecutionStep> = mutableListOf(),
        val amrapLoops: MutableList<AmrapLoop> = mutableListOf(),
    ) {
        constructor(steps: List<ExecutionStep>) : this(steps.toMutableList())
    }
}
