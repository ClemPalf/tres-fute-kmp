package com.tresfute.kmp.feature.companion.presentation

import androidx.lifecycle.viewModelScope
import com.tresfute.kmp.core.engine.MatchState
import com.tresfute.kmp.core.mvi.BlocObserver
import com.tresfute.kmp.core.mvi.BlocViewModel
import com.tresfute.kmp.core.mvi.NoOpBlocObserver
import com.tresfute.kmp.core.solver.AdviceMode
import com.tresfute.kmp.core.solver.MatchAdvisor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Bloc-style ViewModel coordinating cancellable on-device neural move analysis and match forecasts.
 *
 * Automatically debounces quick analysis whenever the recorded paper match changes, cancels
 * obsolete searches immediately, and streams intermediate search progress to the UI.
 */
public class AdvisorViewModel(
    private val advisorLoader: suspend () -> MatchAdvisor,
    private val computationDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val autoDebounceMs: Long = 700L,
    private val planningKeyProvider: () -> Long = { Random.nextLong(1L, 0xffffffffL) },
    observer: BlocObserver = NoOpBlocObserver,
) : BlocViewModel<AdvisorUiState, AdvisorEvent, AdvisorEffect>(
    initialState = AdvisorUiState(),
    observer = observer,
) {

    private var cachedAdvisor: MatchAdvisor? = null
    private var latestMatch: MatchState? = null
    private var activeJob: Job? = null

    override fun onEvent(event: AdvisorEvent) {
        when (event) {
            is AdvisorEvent.MatchChanged -> handleMatchChanged(event.match)
            is AdvisorEvent.RunAnalysis -> startAnalysis(mode = event.mode, debounceMs = 0L)
            AdvisorEvent.CancelAnalysis -> cancelActiveJob()
        }
    }

    private fun handleMatchChanged(match: MatchState) {
        if (latestMatch == match) return
        latestMatch = match
        activeJob?.cancel()
        activeJob = null
        emit {
            copy(
                isBusy = false,
                errorMessage = null,
                progress = null,
                phaseLabel = "",
                elapsedSeconds = 0,
                analyzedMatch = null,
                analysis = null,
            )
        }
        startAnalysis(mode = AdviceMode.QUICK, debounceMs = autoDebounceMs)
    }

    private fun cancelActiveJob() {
        activeJob?.cancel()
        activeJob = null
        emit {
            copy(
                isBusy = false,
                phaseLabel = "",
                progress = null,
            )
        }
    }

    private fun startAnalysis(mode: AdviceMode, debounceMs: Long) {
        val targetMatch = latestMatch ?: return
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            emit {
                copy(
                    isBusy = true,
                    mode = mode,
                    errorMessage = null,
                    phaseLabel = if (cachedAdvisor == null) "Loading on-device neural policy" else "Reading the current position",
                    progress = null,
                    elapsedSeconds = 0,
                )
            }

            val ticker = launch {
                var seconds = 0
                while (isActive) {
                    delay(1000L)
                    seconds++
                    emit { copy(elapsedSeconds = seconds) }
                }
            }

            try {
                val advisor = cachedAdvisor ?: withContext(computationDispatcher) {
                    advisorLoader()
                }.also { loaded ->
                    cachedAdvisor = loaded
                    emit { copy(isModelLoaded = true, phaseLabel = "Reading the current position") }
                }

                val key = planningKeyProvider()
                val finalResult = withContext(computationDispatcher) {
                    advisor.analyze(
                        match = targetMatch,
                        mode = mode,
                        planningKey = key,
                        onProgress = { progress ->
                            emit { copy(phaseLabel = progress.phase, progress = progress) }
                        },
                        onPartialResult = { partial ->
                            emit { copy(analyzedMatch = targetMatch, analysis = partial) }
                        },
                    )
                }

                emit {
                    copy(
                        isBusy = false,
                        phaseLabel = "Analysis ready",
                        progress = null,
                        analyzedMatch = targetMatch,
                        analysis = finalResult,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                emit {
                    copy(
                        isBusy = false,
                        phaseLabel = "",
                        progress = null,
                        errorMessage = error.message ?: "Unable to run on-device analysis.",
                    )
                }
            } finally {
                ticker.cancel()
            }
        }
    }
}
