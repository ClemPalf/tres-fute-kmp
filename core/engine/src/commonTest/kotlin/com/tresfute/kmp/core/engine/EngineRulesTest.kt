package com.tresfute.kmp.core.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class EngineRulesTest {

    @Test
    fun actionCatalogHasExact214EntriesAndStableIds() {
        assertEquals(214, GameEngine.ACTION_CATALOG.size)
        assertEquals(Action.Place(DieColor.YELLOW, Area.YELLOW, 0), GameEngine.ACTION_CATALOG[0])
        assertEquals(Action.Place(DieColor.WHITE, Area.PURPLE, 0), GameEngine.ACTION_CATALOG[179])
        assertEquals(Action.BonusMove(Area.YELLOW, 0), GameEngine.ACTION_CATALOG[180])
        assertEquals(Action.BonusMove(Area.PURPLE, 0), GameEngine.ACTION_CATALOG[209])
        assertEquals(Action.Roll, GameEngine.ACTION_CATALOG[GameEngine.ROLL_ACTION_ID])
        assertEquals(Action.Reroll, GameEngine.ACTION_CATALOG[GameEngine.REROLL_ACTION_ID])
        assertEquals(Action.Pass, GameEngine.ACTION_CATALOG[GameEngine.PASS_ACTION_ID])
        assertEquals(Action.Finish, GameEngine.ACTION_CATALOG[GameEngine.FINISH_ACTION_ID])

        GameEngine.ACTION_CATALOG.forEachIndexed { index, action ->
            assertEquals(index, GameEngine.actionId(action))
            assertEquals(action, GameEngine.actionFromKey(GameEngine.actionKey(action)))
        }
    }

    @Test
    fun lowerDiceMoveToPlatterAndBlueUsesBluePlusWhiteSum() {
        var state = GameEngine.createGame(42L)
        state = GameEngine.applyAction(state, Action.Roll)

        val rolled = state.dice
        val blueSum = rolled.first { it.color == DieColor.BLUE }.value +
            rolled.first { it.color == DieColor.WHITE }.value
        val legal = GameEngine.getLegalActions(state)
        assertTrue(Action.Place(DieColor.BLUE, Area.BLUE, blueSum - 2) in legal)

        val chosen = legal.filterIsInstance<Action.Place>().first()
        val chosenValue = rolled.first { it.color == chosen.die }.value
        val after = GameEngine.applyAction(state, chosen)

        assertEquals(DieStatus.KEPT, after.dice.first { it.color == chosen.die }.status)
        for (die in rolled) {
            if (die.color != chosen.die && die.value < chosenValue) {
                assertEquals(DieStatus.PLATTER, after.dice.first { it.color == die.color }.status)
            }
        }
    }

    @Test
    fun soloSeededEpisodesTerminateAndReplayDeterministically() {
        for (seed in 1L..25L) {
            var state = GameEngine.createGame(seed)
            var steps = 0
            while (state.phase != Phase.OVER && steps < 2000) {
                val legal = GameEngine.getLegalActions(state)
                assertTrue(legal.isNotEmpty(), "Expected legal moves before game over on seed $seed")
                val mask = GameEngine.getActionMask(state)
                assertEquals(legal.size, mask.count { it })
                state = GameEngine.applyAction(state, legal.first())
                steps++
            }
            assertEquals(Phase.OVER, state.phase)
            assertEquals(6, state.round)
            assertEquals(state, GameEngine.replay(seed, state.history))
            assertEquals(209, MatchObservation.observeGame(state).size)
        }
    }

    @Test
    fun threePlayerMatchesSharePlatterResolveRoundFourBonusAndReplayDeterministically() {
        val names = listOf("Alice", "Bob", "Charlie")
        for (seed in 10L..30L) {
            var match = MatchEngine.createMatch(names, seed)
            assertEquals(5, match.rounds)
            var sawRoundFourBonus = false
            var steps = 0

            while (match.stage != MatchStage.OVER && steps < 3000) {
                if (match.stage == MatchStage.ROUND_BONUS) sawRoundFourBonus = true
                val legal = MatchEngine.getMatchLegalActions(match)
                assertTrue(legal.isNotEmpty())
                val obs = MatchObservation.observeMatch(match)
                assertEquals(638, obs.size)
                assertTrue(obs.all { it.isFinite() })
                match = MatchEngine.applyMatchAction(match, legal.first())
                steps++
            }

            assertEquals(MatchStage.OVER, match.stage)
            assertEquals(5, match.round)
            assertTrue(sawRoundFourBonus)
            assertEquals(match, MatchEngine.replayMatch(names, seed, match.history))

            val standings = MatchEngine.getStandings(match)
            assertEquals(3, standings.size)
            assertEquals(1, standings.first().rank)
            assertTrue(standings[0].score.total >= standings[1].score.total)
            assertTrue(standings[1].score.total >= standings[2].score.total)
        }
    }

    @Test
    fun rejectsInvalidPlayerConfigurationAndIllegalActions() {
        assertFailsWith<IllegalArgumentException> { MatchEngine.createMatch(listOf("Solo")) }
        assertFailsWith<IllegalArgumentException> { MatchEngine.createMatch(listOf("Alice", "alice", "Bob")) }
        val match = MatchEngine.createMatch(listOf("Alice", "Bob", "Charlie"), 7L)
        assertFailsWith<IllegalArgumentException> { MatchEngine.applyMatchAction(match, Action.Finish) }
    }
}
