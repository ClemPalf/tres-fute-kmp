package com.tresfute.kmp.core.engine

/**
 * Fixed-size numerical observation encoders matching the trained solo (209) and three-player (638)
 * neural policies. RNG, seed, and replay history are intentionally omitted from observations.
 */
public object MatchObservation {
    public const val SINGLE_OBSERVATION_SIZE: Int = 209
    public const val MATCH_OBSERVATION_SIZE: Int = 638

    public fun observeGame(state: GameState, target: FloatArray = FloatArray(SINGLE_OBSERVATION_SIZE), offset: Int = 0): FloatArray {
        var cursor = offset
        target[cursor++] = state.round / 6f
        target[cursor++] = if (state.role == Role.ACTIVE) 1f else 0f
        target[cursor++] = if (state.role == Role.PASSIVE) 1f else 0f
        target[cursor++] = if (state.phase == Phase.ROLL) 1f else 0f
        target[cursor++] = if (state.phase == Phase.CHOOSE) 1f else 0f
        target[cursor++] = if (state.phase == Phase.EXTRA) 1f else 0f
        target[cursor++] = if (state.phase == Phase.OVER) 1f else 0f
        target[cursor++] = state.rolls / 3f
        target[cursor++] = state.rerolls / 10f
        target[cursor++] = state.extras / 10f
        target[cursor++] = state.foxes / 5f

        for (die in state.dice) {
            target[cursor++] = die.value / 6f
            target[cursor++] = if (die.status == DieStatus.AVAILABLE) 1f else 0f
            target[cursor++] = if (die.status == DieStatus.KEPT) 1f else 0f
            target[cursor++] = if (die.status == DieStatus.PLATTER) 1f else 0f
            target[cursor++] = if (die.color in state.extraUsed) 1f else 0f
        }

        for (marked in state.sheet.yellow) {
            target[cursor++] = if (marked) 1f else 0f
        }
        for (marked in state.sheet.blue) {
            target[cursor++] = if (marked) 1f else 0f
        }
        target[cursor++] = state.sheet.green / 11f
        for (i in 0 until 11) {
            target[cursor++] = (state.sheet.orange.getOrNull(i) ?: 0) / 18f
        }
        for (i in 0 until 11) {
            target[cursor++] = (state.sheet.purple.getOrNull(i) ?: 0) / 6f
        }
        target[cursor++] = state.pending.size / 16f
        for (i in 0 until 16) {
            val bonus = state.pending.getOrNull(i)
            target[cursor++] = if (bonus?.area == BonusTarget.ANY) 1f else 0f
            target[cursor++] = if (bonus?.area == BonusTarget.YELLOW) 1f else 0f
            target[cursor++] = if (bonus?.area == BonusTarget.BLUE) 1f else 0f
            target[cursor++] = if (bonus?.area == BonusTarget.GREEN) 1f else 0f
            target[cursor++] = if (bonus?.area == BonusTarget.ORANGE) 1f else 0f
            target[cursor++] = if (bonus?.area == BonusTarget.PURPLE) 1f else 0f
            target[cursor++] = (bonus?.value ?: 0) / 6f
        }
        val score = GameEngine.getScore(state)
        target[cursor++] = score.yellow / 100f
        target[cursor++] = score.blue / 100f
        target[cursor++] = score.green / 100f
        target[cursor++] = score.orange / 100f
        target[cursor++] = score.purple / 100f
        check(cursor - offset == SINGLE_OBSERVATION_SIZE) {
            "Expected $SINGLE_OBSERVATION_SIZE features, wrote ${cursor - offset}"
        }
        return target
    }

    public fun validateThreePlayerMatch(match: MatchState) {
        require(
            match.version == 1 &&
                match.mode == "multiplayer" &&
                match.players.size == 3 &&
                match.rounds == 5 &&
                match.round in 1..5 &&
                match.currentPlayer in 0..2 &&
                match.activePlayer in 0..2 &&
                match.players.all { it.game.version == 1 && it.game.dice.size == 6 },
        ) {
            "Expected a complete three-player MatchState."
        }
    }

    /**
     * Encodes the full 638-feature three-player observation from [perspective]'s seat:
     * own 209 fields, then clockwise opponents' 209 fields each, then 11 relative match fields.
     */
    public fun observeMatch(match: MatchState, perspective: Int = match.currentPlayer): FloatArray {
        validateThreePlayerMatch(match)
        require(perspective in 0..2) { "Invalid player seat: $perspective" }

        val out = FloatArray(MATCH_OBSERVATION_SIZE)
        for (seatOffset in 0 until 3) {
            val seat = (perspective + seatOffset) % 3
            observeGame(match.players[seat].game, target = out, offset = seatOffset * SINGLE_OBSERVATION_SIZE)
        }
        var cursor = 3 * SINGLE_OBSERVATION_SIZE
        for (seatOffset in 0 until 3) {
            out[cursor++] = if (match.activePlayer == (perspective + seatOffset) % 3) 1f else 0f
        }
        for (seatOffset in 0 until 3) {
            out[cursor++] = if (match.currentPlayer == (perspective + seatOffset) % 3) 1f else 0f
        }
        out[cursor++] = if (match.stage == MatchStage.ACTIVE) 1f else 0f
        out[cursor++] = if (match.stage == MatchStage.PASSIVE) 1f else 0f
        out[cursor++] = if (match.stage == MatchStage.ROUND_BONUS) 1f else 0f
        out[cursor++] = if (match.stage == MatchStage.OVER) 1f else 0f
        out[cursor++] = match.rounds / 6f
        check(cursor == MATCH_OBSERVATION_SIZE) { "Expected $MATCH_OBSERVATION_SIZE features, wrote $cursor" }
        return out
    }

    /**
     * Strips seed, RNG state, history, and logs so lookahead simulations never see real future dice.
     */
    public fun sanitizeForPlanning(match: MatchState, planningSeed: Long): MatchState {
        validateThreePlayerMatch(match)
        val normalizedSeed = XorShift32.normalizeSeed(planningSeed)
        val initialRng = XorShift32.initialRng(normalizedSeed)
        return match.copy(
            seed = normalizedSeed,
            rng = initialRng,
            history = emptyList(),
            players = match.players.map { player ->
                player.copy(
                    game = player.game.copy(
                        seed = normalizedSeed,
                        rng = initialRng,
                        history = emptyList(),
                        log = emptyList(),
                    ),
                )
            },
        )
    }
}
