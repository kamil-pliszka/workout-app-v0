package com.pl.myworkoutapp.domain.execution

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*

/**
 * Runtime workflow engine dla wykonywania treningu.
 * Odpowiada za:
 *
 * utrzymywanie runtime state workoutu
 * wykonywanie komend (Pause, Resume, Skip, Tick)
 * zarządzanie timerem
 * przejścia między krokami
 * workflow wykonania treningu
 */
class WorkoutExecutionEngine(
    private val stateMachine: ExecutionStateMachine,
    private val timer: ExecutionTimer,
    private val signalResolver: ExecutionSignalResolver,
    private val eventResolver: ExecutionEventResolver,
) {
    private val _state = MutableStateFlow<WorkoutExecutionRuntime?>(null)
    val state = _state.asStateFlow()

    private val _signals = Channel<ExecutionSignal>(Channel.BUFFERED)
    val signals = _signals.receiveAsFlow()

    private val _events = Channel<ExecutionEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var timerJob: Job? = null

    fun start(
        initial: WorkoutExecutionRuntime,
        scope: CoroutineScope
    ) {
        timerJob?.cancel()
        _state.value = initial
        emitSignal(
            ExecutionSignal.KeepScreenOn(true)
        )

        timerJob = scope.launch {
            timer.ticker().collect {
                dispatch(ExecutionCommand.Tick)
            }
        }
    }

    fun stop() {
        emitSignal(
            ExecutionSignal.KeepScreenOn(false)
        )
        timerJob?.cancel()
        timerJob = null
        _state.value = null
    }

    fun dispatch(command: ExecutionCommand) {
        val current = _state.value ?: return
        val newState = stateMachine.transition(current, command)
        _state.value = newState

        eventResolver.resolve(
            old = current,
            new = newState,
            command = command,
        ).forEach {
            emitEvent(it)
        }

        val oldKeepOn = shouldKeepScreenOn(current.state)
        val newKeepOn = shouldKeepScreenOn(newState.state)

        if (oldKeepOn != newKeepOn) {
            emitSignal(
                ExecutionSignal.KeepScreenOn(newKeepOn)
            )
        }

        val signals = signalResolver.resolve(
            old = current,
            command = command,
            new = newState
        )

        signals.forEach {
            emitSignal(it)
        }
    }

    private fun emitSignal(signal: ExecutionSignal) {
        println("Engine: emitSignal: $signal")
        _signals.trySend(signal)
    }

    private fun emitEvent(event: ExecutionEvent) {
        println("Engine: emitEvent: $event")
        _events.trySend(event)
    }

    private fun shouldKeepScreenOn(
        runtimeState: RuntimeState
    ): Boolean {
        return runtimeState is RunningState
    }
}
