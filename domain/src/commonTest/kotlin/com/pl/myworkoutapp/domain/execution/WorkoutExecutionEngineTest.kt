package com.pl.myworkoutapp.domain.execution

import com.pl.myworkoutapp.domain.model.Difficulty
import com.pl.myworkoutapp.domain.model.exercise.CustomExercise
import com.pl.myworkoutapp.domain.model.exercise.Equipment
import com.pl.myworkoutapp.domain.model.exercise.ExerciseId
import com.pl.myworkoutapp.domain.model.exercise.ExerciseType
import com.pl.myworkoutapp.domain.model.exercise.MuscleGroup
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.workout.CustomWorkout
import com.pl.myworkoutapp.domain.model.workout.WorkoutId
import com.pl.myworkoutapp.domain.model.workout.WorkoutSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class WorkoutExecutionEngineTest {

    @Test
    fun dispatch_updatesStateAtomically_whenCommandsAreConcurrent() = runBlocking {
        val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val timerScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = WorkoutExecutionEngine(
            stateMachine = ExecutionStateMachine(),
            timer = ExecutionTimer(),
            signalResolver = ExecutionSignalResolver(),
            eventResolver = ExecutionEventResolver(),
            eventProcessor = {},
            persistenceScope = persistenceScope,
        )

        engine.start(runtime(stepCount = 64), timerScope)
        timerScope.cancel()
        val dispatchGate = CompletableDeferred<Unit>()
        val dispatches = (0 until 64).map {
            async(Dispatchers.Default) {
                dispatchGate.await()
                engine.dispatch(ExecutionCommand.Skip)
            }
        }
        dispatchGate.complete(Unit)
        dispatches.awaitAll()

        assertIs<FinishedState>(engine.state.value?.state)
        engine.stop()
        persistenceScope.cancel()
    }

    @Test
    fun stop_emitsKeepScreenOffOnlyOncePerStartedRuntime() = runBlocking {
        val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val timerScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = WorkoutExecutionEngine(
            stateMachine = ExecutionStateMachine(),
            timer = ExecutionTimer(),
            signalResolver = ExecutionSignalResolver(),
            eventResolver = ExecutionEventResolver(),
            eventProcessor = {},
            persistenceScope = persistenceScope,
        )
        val signals = async { engine.signals.take(2).toList() }

        engine.start(runtime(), timerScope)
        engine.stop()
        engine.stop()

        assertEquals(
            listOf(
                ExecutionSignal.KeepScreenOn(true),
                ExecutionSignal.KeepScreenOn(false),
            ),
            signals.await(),
        )
        assertNull(engine.state.value)
        persistenceScope.cancel()
        timerScope.cancel()
    }

    @Test
    fun stop_beforeStart_doesNotEmitKeepScreenOff() = runBlocking {
        val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = WorkoutExecutionEngine(
            stateMachine = ExecutionStateMachine(),
            timer = ExecutionTimer(),
            signalResolver = ExecutionSignalResolver(),
            eventResolver = ExecutionEventResolver(),
            eventProcessor = {},
            persistenceScope = persistenceScope,
        )

        engine.stop()

        assertNull(withTimeoutOrNull(50.milliseconds) { engine.signals.first() })
        persistenceScope.cancel()
    }

    @Test
    fun stop_drainsBufferedPersistenceEventsOutsideTimerScope() = runBlocking {
        val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val timerScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val firstEventStarted = CompletableDeferred<Unit>()
        val allowPersistence = CompletableDeferred<Unit>()
        val persistedEvents = mutableListOf<ExecutionEvent>()
        var isFirstEvent = true
        val engine = WorkoutExecutionEngine(
            stateMachine = ExecutionStateMachine(),
            timer = ExecutionTimer(),
            signalResolver = ExecutionSignalResolver(),
            eventResolver = ExecutionEventResolver(),
            eventProcessor = { event ->
                if (isFirstEvent) {
                    isFirstEvent = false
                    firstEventStarted.complete(Unit)
                    allowPersistence.await()
                }
                persistedEvents += event
            },
            persistenceScope = persistenceScope,
        )
        val persistenceDrained = async { engine.persistenceErrors.toList() }

        engine.start(runtime(), timerScope)
        timerScope.cancel()
        engine.dispatch(ExecutionCommand.Skip)
        firstEventStarted.await()
        engine.stop()
        allowPersistence.complete(Unit)
        persistenceDrained.await()

        assertIs<ExecutionEvent.ExerciseSkipped>(persistedEvents[0])
        assertEquals(ExecutionEvent.StepStarted(1L, 1), persistedEvents[1])
        persistenceScope.cancel()
        timerScope.cancel()
    }

    private fun runtime(stepCount: Int = 2) = WorkoutExecutionRuntime(
        workout = CustomWorkout(
            id = WorkoutId.Custom(1L),
            name = "Test Workout",
            description = null,
            imageUri = null,
            basedOn = null,
            difficulty = Difficulty.BEGINNER,
            items = emptyList(),
            estimatedDuration = 60,
            baseKcalPerKg = 1.0,
        ),
        session = WorkoutSession(
            id = 1L,
            planId = null,
            workoutId = WorkoutId.Custom(1L),
            startTime = Instant.fromEpochSeconds(0),
            endTime = null,
            progress = 0f,
            completed = false,
            estimatedDuration = 60,
            estimatedCalories = 100,
            executionTime = 0.0,
            calories = 0.0,
            currentStepIndex = null,
            performedExercises = emptyList(),
        ),
        plan = ExecutionPlan(
            steps = (1..stepCount).map { exerciseStep(it.toLong()) },
        ),
        state = ExerciseState(
            stepIndex = 0,
            targetState = ExerciseTargetState.Manual,
            startTime = Instant.fromEpochSeconds(0),
        ),
        weightKg = 75.0,
    )

    private fun exerciseStep(id: Long) = ExecutionStep.ExerciseStep(
        exercise = CustomExercise(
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
        ),
        quantity = Quantity(QuantityType.REPS, 10),
    )

}
