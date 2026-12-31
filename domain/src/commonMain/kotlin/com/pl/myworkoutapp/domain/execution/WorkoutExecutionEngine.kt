package com.pl.myworkoutapp.domain.execution

import com.pl.myworkoutapp.core.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Instant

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
    private val eventProcessor: ExecutionEventProcessor,
    private val persistenceScope: CoroutineScope,
) {
    private val _state = MutableStateFlow<WorkoutExecutionRuntime?>(null)
    val state = _state.asStateFlow()

    private val _signals = Channel<ExecutionSignal>(Channel.BUFFERED)
    val signals = _signals.receiveAsFlow()

    private val _events = Channel<ExecutionEvent>(Channel.UNLIMITED)
    private var timerJob: Job? = null
    private val _persistenceErrors = Channel<Throwable>(Channel.BUFFERED)
    val persistenceErrors = _persistenceErrors.receiveAsFlow()

    fun start(
        initial: WorkoutExecutionRuntime,
        scope: CoroutineScope
    ) {
        timerJob?.cancel()
        _state.value = initial
        persistenceScope.launch {
            try {
                _events.receiveAsFlow().collect { event ->
                    try {
                        eventProcessor.handle(event)
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        Log.e("WorkoutExecutionEngine", "Failed to persist execution event", e)
                        _persistenceErrors.trySend(e)
                    }
                }
            } finally {
                _persistenceErrors.close()
            }
        }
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
        while (true) {
            val current = _state.value ?: break
            if (_state.compareAndSet(current, null)) {
                emitSignal(ExecutionSignal.KeepScreenOn(false))
                break
            }
        }
        timerJob?.cancel()
        timerJob = null
        _events.close()
    }

    fun dispatch(command: ExecutionCommand) {
        val now = Clock.System.now()
        var current = _state.value ?: return
        while (true) {
            val newState = stateMachine.transition(current, command, now)
            if (_state.compareAndSet(current, newState)) {
                dispatchTransition(current, newState, command, now)
                return
            }
            current = _state.value ?: return
        }
    }

    private fun dispatchTransition(
        current: WorkoutExecutionRuntime,
        newState: WorkoutExecutionRuntime,
        command: ExecutionCommand,
        now: Instant,
    ) {
        eventResolver.resolve(
            old = current,
            new = newState,
            command = command,
            now = now,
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
