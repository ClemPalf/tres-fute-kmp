package com.tresfute.kmp.core.mvi

/**
 * Observes lifecycle events, state transitions, and errors emitted by [BlocViewModel] instances.
 *
 * Mirrors Flutter Bloc's `BlocObserver` to keep logging, analytics, and test assertions decoupled
 * from feature logic.
 */
public interface BlocObserver {
    public fun <E : UiEvent> onEvent(blocName: String, event: E) {}

    public fun <S : UiState, E : UiEvent> onTransition(blocName: String, transition: Transition<S, E>) {}

    public fun onError(blocName: String, event: UiEvent?, error: Throwable) {}
}

/**
 * Default [BlocObserver] that performs no work.
 */
public data object NoOpBlocObserver : BlocObserver
