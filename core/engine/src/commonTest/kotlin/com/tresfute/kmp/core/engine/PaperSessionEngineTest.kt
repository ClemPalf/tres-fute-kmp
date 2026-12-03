package com.tresfute.kmp.core.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PaperSessionEngineTest {

    private val physical = mapOf(
        DieColor.YELLOW to 1,
        DieColor.BLUE to 2,
        DieColor.GREEN to 3,
        DieColor.ORANGE to 4,
        DieColor.PURPLE to 5,
        DieColor.WHITE to 6,
    )

    private fun fresh(): PaperSession = PaperSessionEngine.createSession(listOf("Alice", "Bob", "Charlie"), 123L)

    @Test
    fun requiresCompletePhysicalDiceInputWithoutMutatingOnError() {
        val session = fresh()
        assertFailsWith<IllegalArgumentException> {
            PaperSessionEngine.applyPaperAction(session, Action.Roll)
        }
        assertFailsWith<IllegalArgumentException> {
            PaperSessionEngine.applyPaperAction(session, Action.Roll, physical + (DieColor.BLUE to 7))
        }

        val rolled = PaperSessionEngine.applyPaperAction(session, Action.Roll, physical)
        assertEquals(listOf(1, 2, 3, 4, 5, 6), rolled.match.players[0].game.dice.map { it.value })
    }

    @Test
    fun keepsSelectedAndPlatterDiceFixedOnSubsequentRollsAndSpendsRerolls() {
        var session = PaperSessionEngine.applyPaperAction(fresh(), Action.Roll, physical)
        session = PaperSessionEngine.applyPaperAction(session, Action.Place(DieColor.GREEN, Area.GREEN, 0))
        session = PaperSessionEngine.applyPaperAction(
            session,
            Action.Roll,
            mapOf(DieColor.ORANGE to 6, DieColor.PURPLE to 1, DieColor.WHITE to 2),
        )
        val before = session.match.players[0].game
        val next = PaperSessionEngine.applyPaperAction(
            session,
            Action.Reroll,
            mapOf(DieColor.ORANGE to 2, DieColor.PURPLE to 3, DieColor.WHITE to 4),
        )
        val after = next.match.players[0].game

        assertEquals(before.rolls, after.rolls)
        assertEquals(before.rerolls - 1, after.rerolls)
        assertEquals(before.dice.take(3), after.dice.take(3))
        assertEquals(listOf(2, 3, 4), after.dice.drop(3).map { it.value })
    }

    @Test
    fun usesBluePlusWhiteSumAndSharesPlatterWithBothPassivePlayers() {
        var session = PaperSessionEngine.applyPaperAction(fresh(), Action.Roll, physical)
        assertTrue(Action.Place(DieColor.BLUE, Area.BLUE, 6) in MatchEngine.getMatchLegalActions(session.match))

        session = PaperSessionEngine.applyPaperAction(session, Action.Place(DieColor.WHITE, Area.ORANGE, 0))
        val activeDice = session.match.players[0].game.dice
        session = PaperSessionEngine.applyPaperAction(session, Action.Finish)

        assertEquals(1, session.match.currentPlayer)
        assertEquals(activeDice, session.match.players[1].game.dice)

        var guard = 0
        while (session.match.currentPlayer == 1 && guard++ < 20) {
            val legal = MatchEngine.getMatchLegalActions(session.match)
            val move = legal.firstOrNull { it == Action.Finish } ?: legal.first()
            session = PaperSessionEngine.applyPaperAction(session, move)
        }
        assertEquals(2, session.match.currentPlayer)
        assertEquals(activeDice, session.match.players[2].game.dice)
    }

    @Test
    fun persistsActualDiceAndSupportsUndoAfterRestoringJsonBackup() {
        val initial = fresh()
        val rolled = PaperSessionEngine.applyPaperAction(initial, Action.Roll, physical)
        val encoded = PaperSessionEngine.encodeBackup(rolled)
        val restored = PaperSessionEngine.restoreSession(encoded)

        assertEquals(rolled, restored)
        assertEquals(initial, PaperSessionEngine.undoPaperAction(restored))
        assertFailsWith<IllegalArgumentException> {
            PaperSessionEngine.restoreSession("""{"version":1,"format":"tres-fute-paper","initial":{},"events":[]}""")
        }
    }

    @Test
    fun recordsCompleteFiveRoundGameAndRestoresCleanly() {
        var session = fresh()
        var steps = 0
        var rolls = 0
        while (session.match.stage != MatchStage.OVER && steps++ < 2000) {
            val action = MatchEngine.getMatchLegalActions(session.match).first()
            val dice = if (action == Action.Roll || action == Action.Reroll) {
                val available = session.match.players[session.match.currentPlayer].game.dice
                    .filter { it.status == DieStatus.AVAILABLE }
                val values = available.associate { die ->
                    die.color to (1 + ((rolls + DieColor.entries.indexOf(die.color) * 3) % 6))
                }
                rolls++
                values
            } else {
                null
            }
            session = PaperSessionEngine.applyPaperAction(session, action, dice)
        }
        assertEquals(MatchStage.OVER, session.match.stage)
        assertEquals(5, session.match.round)
        val restored = PaperSessionEngine.restoreSession(PaperSessionEngine.encodeBackup(session))
        assertEquals(session, restored)
    }
}
