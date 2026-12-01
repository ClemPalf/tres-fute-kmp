package com.tresfute.kmp.core.mvi

/**
 * Marker interface for immutable UI state rendered by a screen or feature.
 *
 * Implementations should be Kotlin `data class`es holding only immutable properties.
 */
public interface UiState

/**
 * Marker interface for discrete user intents and lifecycle events dispatched into a [BlocViewModel].
 */
public interface UiEvent

/**
 * Marker interface for one-shot side effects (such as snackbars, navigation, or export triggers).
 */
public interface UiEffect

/**
 * Represents a state transition caused by an optional [event].
 */
public data class Transition<S : UiState, E : UiEvent>(
    public val currentState: S,
    public val event: E?,
    public val nextState: S,
)
