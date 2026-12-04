package com.tresfute.kmp.core.solver

import com.tresfute.kmp.core.engine.Action
import com.tresfute.kmp.core.engine.DieColor
import com.tresfute.kmp.core.engine.MatchEngine
import com.tresfute.kmp.core.engine.PaperSessionEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SolverVerificationTest {

    private fun loadBundledPolicy(): DensePolicyNetwork {
        val stream = requireNotNull(
            this::class.java.classLoader.getResourceAsStream("tres_fute_policy_3p.bin"),
        ) { "Bundled policy weights missing from test classpath." }
        return stream.use { DensePolicyNetwork.fromBinary(it.readBytes()) }
    }

    @Test
    fun bundledPolicyMatchesPyTorchGoldenLogitsWithinTolerance() {
        val policy = loadBundledPolicy()
        assertEquals(638, policy.inputSize)
        assertEquals(256, policy.hiddenSize)
        assertEquals(2, policy.depth)
        assertEquals(214, policy.actionCount)

        val probe = FloatArray(638)
        probe[0] = 1f / 6f
        probe[1] = 1f
        probe[4] = 1f
        probe[7] = 1f / 3f
        probe[8] = 1f / 10f
        for (c in 0 until 6) {
            probe[11 + c * 5] = (c + 1) / 6f
            probe[11 + c * 5 + 1] = 1f
        }
        probe[627] = 1f
        probe[630] = 1f
        probe[633] = 1f
        probe[637] = 5f / 6f

        val logits = policy.forwardLogits(probe)
        val expectedFirst5 = floatArrayOf(4.921909f, -3.847348f, -2.128551f, 0.006055f, 4.941095f)
        val expectedLast5 = floatArrayOf(-1.789685f, -0.013748f, -1.383099f, -1.029110f, -0.955251f)
        for (i in 0 until 5) {
            assertTrue(
                abs(logits[i] - expectedFirst5[i]) < 1e-4f,
                "Logit[$i] mismatch: expected ${expectedFirst5[i]}, got ${logits[i]}",
            )
            assertTrue(
                abs(logits[209 + i] - expectedLast5[i]) < 1e-4f,
                "Logit[${209 + i}] mismatch: expected ${expectedLast5[i]}, got ${logits[209 + i]}",
            )
        }
        val top5 = logits.indices.sortedByDescending { logits[it] }.take(5)
        assertEquals(listOf(47, 48, 52, 54, 51), top5)
    }

    @Test
    fun quickAndBalancedLookaheadRecommendLegalActionsAndValidForecasts() = runTest {
        val policy = loadBundledPolicy()
        val planner = MatchLookaheadPlanner(policy)
        var session = PaperSessionEngine.createSession(listOf("Alice", "Bob", "Charlie"), 42L)
        session = PaperSessionEngine.applyPaperAction(
            session,
            Action.Roll,
            mapOf(
                DieColor.YELLOW to 3,
                DieColor.BLUE to 4,
                DieColor.GREEN to 2,
                DieColor.ORANGE to 5,
                DieColor.PURPLE to 6,
                DieColor.WHITE to 1,
            ),
        )

        val quick = planner.analyze(session.match, AdviceMode.QUICK, planningKey = 101L)
        assertNotNull(quick.suggestedAction)
        assertTrue(quick.suggestedAction in MatchEngine.getMatchLegalActions(session.match))
        assertEquals(3, quick.players.size)
        assertEquals(32, quick.forecastSamples)
        for (projection in quick.players) {
            assertTrue(projection.expectedScore >= projection.currentScore)
            assertTrue(projection.scoreLow <= projection.scoreHigh)
            assertTrue(projection.firstPlaceProbability in 0.0..1.0)
        }

        val partialResults = mutableListOf<SolverAnalysis>()
        val progressEvents = mutableListOf<SolverProgress>()
        val balanced = planner.analyze(
            match = session.match,
            mode = AdviceMode.BALANCED,
            planningKey = 102L,
            onProgress = { progressEvents += it },
            onPartialResult = { partialResults += it },
        )
        assertNotNull(balanced.suggestedAction)
        assertTrue(balanced.suggestedAction in MatchEngine.getMatchLegalActions(session.match))
        assertTrue(balanced.alternatives.size >= 4)
        assertTrue(partialResults.size >= 2)
        assertTrue(progressEvents.isNotEmpty())
    }

    @Test
    fun cancellationStopsLongRunningSearchPromptly() = runTest {
        val policy = loadBundledPolicy()
        val planner = MatchLookaheadPlanner(policy)
        var session = PaperSessionEngine.createSession(listOf("Alice", "Bob", "Charlie"), 7L)
        session = PaperSessionEngine.applyPaperAction(
            session,
            Action.Roll,
            mapOf(
                DieColor.YELLOW to 1,
                DieColor.BLUE to 2,
                DieColor.GREEN to 3,
                DieColor.ORANGE to 4,
                DieColor.PURPLE to 5,
                DieColor.WHITE to 6,
            ),
        )

        var cancelled = false
        val job: Job = launch {
            try {
                planner.analyze(
                    match = session.match,
                    mode = AdviceMode.DEEP,
                    planningKey = 999L,
                    onProgress = { progress ->
                        if (progress.completed >= 8) {
                            this.cancel()
                        }
                    },
                )
            } catch (_: CancellationException) {
                cancelled = true
            }
        }
        job.join()
        assertTrue(cancelled)
    }
}
