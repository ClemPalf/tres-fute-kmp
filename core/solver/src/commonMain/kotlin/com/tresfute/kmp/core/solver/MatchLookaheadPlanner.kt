package com.tresfute.kmp.core.solver

import com.tresfute.kmp.core.engine.GameEngine
import com.tresfute.kmp.core.engine.MatchEngine
import com.tresfute.kmp.core.engine.MatchObservation
import com.tresfute.kmp.core.engine.MatchStage
import com.tresfute.kmp.core.engine.MatchState
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import kotlin.math.floor
import kotlin.math.sqrt
import kotlin.time.TimeSource

/**
 * Pure-Kotlin Monte Carlo rollout planner and three-player outcome forecaster powered by [PolicyNetwork].
 *
 * All simulated future dice come from independent [planningKey]-seeded scenario streams; the real
 * game's RNG, seed, and history are stripped before planning begins.
 */
public class MatchLookaheadPlanner(
    private val policy: PolicyNetwork,
    private val safetyZ: Double = 1.0,
    private val planningSeed: Long = 12345L,
) : MatchAdvisor {

    override suspend fun analyze(
        match: MatchState,
        mode: AdviceMode,
        planningKey: Long,
        onProgress: (SolverProgress) -> Unit,
        onPartialResult: (SolverAnalysis) -> Unit,
    ): SolverAnalysis {
        MatchObservation.validateThreePlayerMatch(match)
        val started = TimeSource.Monotonic.markNow()
        val names = match.players.map { it.name }
        val currentScores = match.players.map { GameEngine.getScore(it.game).total }

        if (match.stage == MatchStage.OVER) {
            return SolverAnalysis(
                actionId = null,
                policyActionId = null,
                playerSeat = null,
                complete = true,
                mode = mode,
                forecastSamples = 0,
                elapsedSeconds = started.elapsedNow().inWholeMilliseconds / 1000.0,
                players = summarizeFinishes(listOf(match), names, currentScores),
                alternatives = emptyList(),
            )
        }

        val scratch = policy.createScratch()
        val rootMask = MatchEngine.getMatchActionMask(match)
        val rootObs = MatchObservation.observeMatch(match)
        val probs = policy.maskedProbabilities(rootObs, rootMask, scratch)
        val legalIds = rootMask.indices.filter { rootMask[it] }
        val orderedLegal = legalIds.sortedWith(
            compareByDescending<Int> { probs[it] }.thenBy { it },
        )
        val preferredActionId = orderedLegal.first()
        val focalSeat = match.currentPlayer

        var chosenActionId = preferredActionId
        var alternatives: List<MoveEstimate> = emptyList()

        onPartialResult(
            SolverAnalysis(
                actionId = chosenActionId,
                policyActionId = preferredActionId,
                playerSeat = focalSeat,
                complete = false,
                mode = mode,
                forecastSamples = 0,
                elapsedSeconds = started.elapsedNow().inWholeMilliseconds / 1000.0,
                players = emptyList(),
                alternatives = emptyList(),
            ),
        )

        if (mode.searchSamples > 0 && legalIds.size > 1) {
            val candidates = selectCandidates(orderedLegal, legalIds, mode.maxCandidates)
            val scenarioSeeds = generateScenarioSeeds(planningSeed, planningKey, mode.searchSamples)
            val totalBranches = candidates.size * mode.searchSamples
            var completedBranches = 0
            onProgress(SolverProgress("Comparing legal moves", 0, totalBranches))

            val returnsByCandidate = Array(candidates.size) { DoubleArray(mode.searchSamples) }
            for (candidateIndex in candidates.indices) {
                val actionId = candidates[candidateIndex]
                val scores = returnsByCandidate[candidateIndex]
                for (sampleIndex in 0 until mode.searchSamples) {
                    currentCoroutineContext().ensureActive()
                    val finished = simulateCompleteMatch(
                        root = match,
                        firstActionId = actionId,
                        scenarioSeed = scenarioSeeds[sampleIndex],
                        scratch = scratch,
                    )
                    scores[sampleIndex] = GameEngine.getScore(finished.players[focalSeat].game).total.toDouble()
                    completedBranches++
                    if (completedBranches % 8 == 0 || completedBranches == totalBranches) {
                        onProgress(SolverProgress("Comparing legal moves", completedBranches, totalBranches))
                        yield()
                    }
                }
            }

            val baseIndex = candidates.indexOf(preferredActionId)
            val baseReturns = returnsByCandidate[baseIndex]
            var bestBound = 0.0
            val builtEstimates = ArrayList<MoveEstimate>(candidates.size)

            for (i in candidates.indices) {
                val actionId = candidates[i]
                val values = returnsByCandidate[i]
                val mean = values.average()
                val se = sampleStdDev(values, mean) / sqrt(mode.searchSamples.toDouble())
                val diffs = DoubleArray(mode.searchSamples) { idx -> values[idx] - baseReturns[idx] }
                val advantage = diffs.average()
                val pairedSe = sampleStdDev(diffs, advantage) / sqrt(mode.searchSamples.toDouble())
                val bound = advantage - safetyZ * pairedSe
                builtEstimates += MoveEstimate(
                    actionId = actionId,
                    estimatedFinalScore = mean,
                    samplingStandardError = se,
                    estimatedGainOverPolicy = advantage,
                    pairedGainStandardError = pairedSe,
                    selectionBound = bound,
                    policyProbability = probs[actionId].toDouble(),
                    samples = mode.searchSamples,
                )
                if (bound > bestBound + SELECTION_EPSILON) {
                    chosenActionId = actionId
                    bestBound = bound
                }
            }
            alternatives = builtEstimates.sortedByDescending { it.estimatedFinalScore }

            onPartialResult(
                SolverAnalysis(
                    actionId = chosenActionId,
                    policyActionId = preferredActionId,
                    playerSeat = focalSeat,
                    complete = false,
                    mode = mode,
                    forecastSamples = 0,
                    elapsedSeconds = started.elapsedNow().inWholeMilliseconds / 1000.0,
                    players = emptyList(),
                    alternatives = alternatives,
                ),
            )
        }

        val forecastSeeds = generateScenarioSeeds(FORECAST_SEED, planningKey, mode.forecastSamples)
        val finishes = ArrayList<MatchState>(mode.forecastSamples)
        onProgress(SolverProgress("Simulating the rest of the game", 0, mode.forecastSamples))
        for (i in 0 until mode.forecastSamples) {
            currentCoroutineContext().ensureActive()
            finishes += simulateCompleteMatch(
                root = match,
                firstActionId = chosenActionId,
                scenarioSeed = forecastSeeds[i],
                scratch = scratch,
            )
            if ((i + 1) % 4 == 0 || i + 1 == mode.forecastSamples) {
                onProgress(SolverProgress("Simulating the rest of the game", i + 1, mode.forecastSamples))
                yield()
            }
        }

        return SolverAnalysis(
            actionId = chosenActionId,
            policyActionId = preferredActionId,
            playerSeat = focalSeat,
            complete = false,
            mode = mode,
            forecastSamples = mode.forecastSamples,
            elapsedSeconds = started.elapsedNow().inWholeMilliseconds / 1000.0,
            players = summarizeFinishes(finishes, names, currentScores),
            alternatives = alternatives,
        )
    }

    private fun selectCandidates(
        orderedLegal: List<Int>,
        legalIds: List<Int>,
        maxCandidates: Int,
    ): List<Int> {
        val selected = if (maxCandidates <= 0) {
            orderedLegal.toMutableList()
        } else {
            orderedLegal.take(maxCandidates).toMutableList()
        }
        // Resource decisions (reroll / finish) can be strategically decisive even at low policy probability.
        for (resourceAction in listOf(GameEngine.REROLL_ACTION_ID, GameEngine.FINISH_ACTION_ID)) {
            if (resourceAction in legalIds && resourceAction !in selected) {
                selected.add(resourceAction)
            }
        }
        return selected
    }

    private fun simulateCompleteMatch(
        root: MatchState,
        firstActionId: Int,
        scenarioSeed: Long,
        scratch: PolicyScratch,
    ): MatchState {
        var state = MatchObservation.sanitizeForPlanning(root, scenarioSeed)
        state = MatchEngine.applyMatchAction(state, GameEngine.ACTION_CATALOG[firstActionId])
        state = advanceForced(state)

        var decisions = 0
        while (state.stage != MatchStage.OVER && decisions < MAX_SIMULATED_DECISIONS) {
            val mask = MatchEngine.getMatchActionMask(state)
            val obs = MatchObservation.observeMatch(state)
            val nextActionId = policy.selectBestAction(obs, mask, scratch)
            state = MatchEngine.applyMatchAction(state, GameEngine.ACTION_CATALOG[nextActionId])
            state = advanceForced(state)
            decisions++
        }
        check(state.stage == MatchStage.OVER) {
            "A simulated three-player rollout did not finish within $MAX_SIMULATED_DECISIONS decisions."
        }
        return state
    }

    private fun advanceForced(initial: MatchState): MatchState {
        var state = initial
        var count = 0
        while (count < MAX_FORCED_STEPS) {
            val legal = MatchEngine.getMatchLegalActions(state)
            if (legal.size != 1) return state
            state = MatchEngine.applyMatchAction(state, legal.first())
            count++
        }
        error("Forced match actions did not terminate.")
    }

    private fun summarizeFinishes(
        finishes: List<MatchState>,
        names: List<String>,
        currentScores: List<Int>,
    ): List<PlayerProjection> {
        val sampleCount = finishes.size
        require(sampleCount > 0) { "At least one simulated finish is required." }

        val seatScores = Array(3) { DoubleArray(sampleCount) }
        val firstPlaceCounts = IntArray(3)
        finishes.forEachIndexed { sampleIdx, finish ->
            val standings = MatchEngine.getStandings(finish)
            for (row in standings) {
                seatScores[row.index][sampleIdx] = row.score.total.toDouble()
                if (row.rank == 1) firstPlaceCounts[row.index]++
            }
        }

        return (0 until 3).map { seat ->
            val scores = seatScores[seat]
            val sorted = scores.sortedArray()
            PlayerProjection(
                seat = seat,
                name = names[seat],
                currentScore = currentScores[seat],
                expectedScore = scores.average(),
                scoreLow = quantile(sorted, 0.10),
                scoreHigh = quantile(sorted, 0.90),
                firstPlaceProbability = firstPlaceCounts[seat].toDouble() / sampleCount,
                samples = sampleCount,
            )
        }
    }

    private fun quantile(sorted: DoubleArray, q: Double): Double {
        if (sorted.size == 1) return sorted[0]
        val pos = q * (sorted.size - 1)
        val lower = floor(pos).toInt()
        val upper = (lower + 1).coerceAtMost(sorted.lastIndex)
        val weight = pos - lower
        return sorted[lower] * (1.0 - weight) + sorted[upper] * weight
    }

    private fun sampleStdDev(values: DoubleArray, mean: Double): Double {
        if (values.size <= 1) return 0.0
        var sumSq = 0.0
        for (value in values) {
            val diff = value - mean
            sumSq += diff * diff
        }
        return sqrt(sumSq / (values.size - 1))
    }

    private fun generateScenarioSeeds(baseSeed: Long, planningKey: Long, count: Int): LongArray {
        var state = mix64(baseSeed xor mix64(planningKey + 0x9e3779b97f4a7c15u.toLong()))
        return LongArray(count) {
            state += 0x9e3779b97f4a7c15u.toLong()
            val mixed = mix64(state)
            val uint32 = (mixed and 0xffffffffL)
            if (uint32 == 0L) 1L else uint32
        }
    }

    private fun mix64(z0: Long): Long {
        var z = z0
        z = (z xor (z ushr 30)) * 0xbf58476d1ce4e5b9u.toLong()
        z = (z xor (z ushr 27)) * 0x94d049bb133111ebu.toLong()
        return z xor (z ushr 31)
    }

    private companion object {
        private const val FORECAST_SEED: Long = 83017L
        private const val SELECTION_EPSILON: Double = 1e-9
        private const val MAX_SIMULATED_DECISIONS: Int = 600
        private const val MAX_FORCED_STEPS: Int = 2000
    }
}
