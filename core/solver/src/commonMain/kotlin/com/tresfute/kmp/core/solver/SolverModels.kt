package com.tresfute.kmp.core.solver

import com.tresfute.kmp.core.engine.Action
import com.tresfute.kmp.core.engine.GameEngine
import com.tresfute.kmp.core.engine.MatchState

/**
 * Advisor search profiles mirroring the Paper Companion's Quick, Compare moves, and Deep search modes.
 */
public enum class AdviceMode(
    public val searchSamples: Int,
    public val maxCandidates: Int,
    public val forecastSamples: Int,
) {
    QUICK(searchSamples = 0, maxCandidates = 0, forecastSamples = 32),
    BALANCED(searchSamples = 64, maxCandidates = 4, forecastSamples = 64),
    DEEP(searchSamples = 1024, maxCandidates = 0, forecastSamples = 128),
}

public data class PlayerProjection(
    public val seat: Int,
    public val name: String,
    public val currentScore: Int,
    public val expectedScore: Double,
    public val scoreLow: Double,
    public val scoreHigh: Double,
    public val firstPlaceProbability: Double,
    public val samples: Int,
)

public data class MoveEstimate(
    public val actionId: Int,
    public val estimatedFinalScore: Double,
    public val samplingStandardError: Double,
    public val estimatedGainOverPolicy: Double,
    public val pairedGainStandardError: Double,
    public val selectionBound: Double,
    public val policyProbability: Double,
    public val samples: Int,
) {
    public val action: Action
        get() = GameEngine.ACTION_CATALOG[actionId]
}

public data class SolverProgress(
    public val phase: String,
    public val completed: Int,
    public val total: Int,
)

public data class SolverAnalysis(
    public val actionId: Int?,
    public val policyActionId: Int?,
    public val playerSeat: Int?,
    public val complete: Boolean,
    public val mode: AdviceMode,
    public val forecastSamples: Int,
    public val elapsedSeconds: Double,
    public val players: List<PlayerProjection>,
    public val alternatives: List<MoveEstimate>,
) {
    public val suggestedAction: Action?
        get() = actionId?.let { GameEngine.ACTION_CATALOG[it] }
}

/**
 * On-device advisor that recommends moves and projects three-player final standings.
 */
public interface MatchAdvisor {
    public suspend fun analyze(
        match: MatchState,
        mode: AdviceMode,
        planningKey: Long,
        onProgress: (SolverProgress) -> Unit = {},
        onPartialResult: (SolverAnalysis) -> Unit = {},
    ): SolverAnalysis
}
