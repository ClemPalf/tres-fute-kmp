package com.tresfute.kmp.feature.companion.presentation

import com.tresfute.kmp.core.engine.Action
import com.tresfute.kmp.core.engine.MatchState
import com.tresfute.kmp.core.mvi.UiEffect
import com.tresfute.kmp.core.mvi.UiEvent
import com.tresfute.kmp.core.mvi.UiState
import com.tresfute.kmp.core.solver.AdviceMode
import com.tresfute.kmp.core.solver.SolverAnalysis
import com.tresfute.kmp.core.solver.SolverProgress

/**
 * Immutable UI state for the on-device neural solver & forecast card.
 */
public data class AdvisorUiState(
    public val isModelLoaded: Boolean = false,
    public val isBusy: Boolean = false,
    public val mode: AdviceMode = AdviceMode.QUICK,
    public val phaseLabel: String = "",
    public val progress: SolverProgress? = null,
    public val elapsedSeconds: Int = 0,
    public val errorMessage: String? = null,
    public val analyzedMatch: MatchState? = null,
    public val analysis: SolverAnalysis? = null,
) : UiState {

    public fun resultFor(match: MatchState): SolverAnalysis? =
        if (analyzedMatch == match) analysis else null

    public fun suggestedActionFor(match: MatchState): Action? =
        resultFor(match)?.suggestedAction
}

public sealed interface AdvisorEvent : UiEvent {
    public data class MatchChanged(val match: MatchState) : AdvisorEvent
    public data class RunAnalysis(val mode: AdviceMode) : AdvisorEvent
    public data object CancelAnalysis : AdvisorEvent
}

public sealed interface AdvisorEffect : UiEffect
