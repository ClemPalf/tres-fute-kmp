package com.tresfute.kmp.core.mvi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Unidirectional MVI [ViewModel] modeled closely after Flutter Bloc.
 *
 * Callers push intents through [dispatch] (analogous to `bloc.add(event)`), observe immutable
 * snapshots through [state] (`StateFlow<S>`), and collect one-shot notifications via [effects].
 * Subclasses override [onEvent] and update state exclusively through [emit].
 */
public abstract class BlocViewModel<S : UiState, E : UiEvent, F : UiEffect>(
    initialState: S,
    private val observer: BlocObserver = NoOpBlocObserver,
) : ViewModel() {

    private val _state: MutableStateFlow<S> = MutableStateFlow(initialState)

    /**
     * Cold-free, always-current immutable state stream observed by the UI.
     */
    public val state: StateFlow<S> = _state.asStateFlow()

    /**
     * Convenience accessor for the latest state value.
     */
    public val currentState: S
        get() = _state.value

    private val _effects: Channel<F> = Channel(capacity = Channel.BUFFERED)

    /**
     * Buffered stream of one-shot [UiEffect]s.
     */
    public val effects: Flow<F> = _effects.receiveAsFlow()

    private val blocName: String
        get() = this::class.simpleName ?: "BlocViewModel"

    private var activeEvent: E? = null

    /**
     * Submits a new [event] to this ViewModel (equivalent to Flutter Bloc's `add(event)`).
     */
    public fun dispatch(event: E) {
        observer.onEvent(blocName, event)
        val previousEvent = activeEvent
        activeEvent = event
        try {
            onEvent(event)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            observer.onError(blocName, event, error)
            onEventError(event, error)
        } finally {
            activeEvent = previousEvent
        }
    }

    /**
     * Handles an incoming [event]. Implementations should update state via [emit] and launch
     * asynchronous work in [viewModelScope] or via [launchEvent].
     */
    protected abstract fun onEvent(event: E)

    /**
     * Hook invoked when [onEvent] or [launchEvent] throws a non-cancellation error.
     */
    protected open fun onEventError(event: E, error: Throwable) {
        // Subclasses can override to surface errors in state or emit an effect.
    }

    /**
     * Atomically transitions state using [reducer] and notifies [observer] when the state changes.
     */
    protected fun emit(reducer: S.() -> S) {
        var transition: Transition<S, E>? = null
        val cause = activeEvent
        _state.update { previous ->
            val next = previous.reducer()
            if (next != previous) {
                transition = Transition(currentState = previous, event = cause, nextState = next)
            }
            next
        }
        transition?.let { observer.onTransition(blocName, it) }
    }

    /**
     * Emits a one-shot [effect] to be consumed by the UI layer.
     */
    protected fun emitEffect(effect: F) {
        _effects.trySend(effect)
    }

    /**
     * Launches asynchronous work bound to [viewModelScope], routing unexpected exceptions through
     * [observer] and [onEventError] while respecting structured cancellation.
     */
    protected fun launchEvent(event: E, block: suspend CoroutineScope.() -> Unit) =
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                observer.onError(blocName, event, error)
                onEventError(event, error)
            }
        }
}
