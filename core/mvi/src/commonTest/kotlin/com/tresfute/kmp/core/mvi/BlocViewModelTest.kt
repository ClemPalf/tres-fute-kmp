package com.tresfute.kmp.core.mvi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class BlocViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private data class CounterState(
        val count: Int = 0,
        val lastError: String? = null,
    ) : UiState

    private sealed interface CounterEvent : UiEvent {
        data object Increment : CounterEvent
        data object AsyncAddFive : CounterEvent
        data object FailSync : CounterEvent
        data object FailAsync : CounterEvent
    }

    private sealed interface CounterEffect : UiEffect {
        data class ReachedMilestone(val value: Int) : CounterEffect
    }

    private class RecordingObserver : BlocObserver {
        val events = mutableListOf<UiEvent>()
        val transitions = mutableListOf<Transition<*, *>>()
        val errors = mutableListOf<Pair<UiEvent?, Throwable>>()

        override fun <E : UiEvent> onEvent(blocName: String, event: E) {
            events += event
        }

        override fun <S : UiState, E : UiEvent> onTransition(blocName: String, transition: Transition<S, E>) {
            transitions += transition
        }

        override fun onError(blocName: String, event: UiEvent?, error: Throwable) {
            errors += event to error
        }
    }

    private class CounterBloc(observer: BlocObserver) :
        BlocViewModel<CounterState, CounterEvent, CounterEffect>(CounterState(), observer) {

        override fun onEvent(event: CounterEvent) {
            when (event) {
                CounterEvent.Increment -> {
                    emit { copy(count = count + 1) }
                    if (currentState.count == 2) {
                        emitEffect(CounterEffect.ReachedMilestone(2))
                    }
                }

                CounterEvent.AsyncAddFive -> launchEvent(event) {
                    emit { copy(count = count + 5) }
                }

                CounterEvent.FailSync -> error("sync boom")

                CounterEvent.FailAsync -> launchEvent(event) {
                    error("async boom")
                }
            }
        }

        override fun onEventError(event: CounterEvent, error: Throwable) {
            emit { copy(lastError = error.message) }
        }
    }

    @Test
    fun dispatchesEventsUpdatesStateEmitsEffectsAndNotifiesObserver() = runTest {
        val observer = RecordingObserver()
        val bloc = CounterBloc(observer)

        bloc.dispatch(CounterEvent.Increment)
        bloc.dispatch(CounterEvent.Increment)

        assertEquals(2, bloc.currentState.count)
        assertEquals(CounterEffect.ReachedMilestone(2), bloc.effects.first())
        assertEquals(listOf<UiEvent>(CounterEvent.Increment, CounterEvent.Increment), observer.events)
        assertEquals(2, observer.transitions.size)
        assertEquals(CounterState(count = 1), observer.transitions[0].nextState)
        assertEquals(CounterState(count = 2), observer.transitions[1].nextState)
    }

    @Test
    fun supportsAsyncEventLaunchesAndCapturesErrors() = runTest {
        val observer = RecordingObserver()
        val bloc = CounterBloc(observer)

        bloc.dispatch(CounterEvent.AsyncAddFive)
        advanceUntilIdle()
        assertEquals(5, bloc.currentState.count)

        bloc.dispatch(CounterEvent.FailSync)
        assertEquals("sync boom", bloc.currentState.lastError)

        bloc.dispatch(CounterEvent.FailAsync)
        advanceUntilIdle()
        assertEquals("async boom", bloc.currentState.lastError)
        assertEquals(2, observer.errors.size)
    }
}
