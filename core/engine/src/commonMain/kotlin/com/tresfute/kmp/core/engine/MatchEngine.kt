package com.tresfute.kmp.core.engine

/**
 * Deterministic 2–4 player match controller sharing dice platters, round bonuses, and tiebreaks.
 */
public object MatchEngine {
    private const val MAX_LOG_ENTRIES: Int = 80

    public fun createMatch(names: List<String>, seed: Long = 1L): MatchState {
        require(names.size in 2..4) { "Choose 2–4 players." }
        val normalized = names.map { it.trim() }
        require(normalized.all { it.isNotEmpty() && it.length <= 24 }) {
            "Player names must contain 1–24 characters."
        }
        require(normalized.map { it.lowercase() }.distinct().size == normalized.size) {
            "Give each player a different name."
        }
        val template = GameEngine.createGame(seed)
        return MatchState(
            version = 1,
            mode = "multiplayer",
            seed = template.seed,
            rng = template.rng,
            players = normalized.map { name -> MatchPlayer(name = name, game = GameEngine.createGame(seed)) },
            round = 1,
            rounds = 8 - normalized.size,
            activePlayer = 0,
            currentPlayer = 0,
            stage = MatchStage.ACTIVE,
            history = emptyList(),
        )
    }

    public fun getMatchLegalActions(match: MatchState): List<Action> =
        if (match.stage == MatchStage.OVER) {
            emptyList()
        } else {
            GameEngine.getLegalActions(match.players[match.currentPlayer].game)
        }

    public fun getMatchActionMask(match: MatchState): BooleanArray {
        val mask = BooleanArray(GameEngine.ACTION_COUNT)
        for (action in getMatchLegalActions(match)) {
            mask[GameEngine.actionId(action)] = true
        }
        return mask
    }

    public fun applyMatchAction(previous: MatchState, action: Action): MatchState {
        val key = GameEngine.actionKey(action)
        require(getMatchLegalActions(previous).any { GameEngine.actionKey(it) == key }) {
            "Illegal match action: $key"
        }
        val nextHistory = previous.history + key
        if (action == Action.Finish) {
            return finishSelection(previous.copy(history = nextHistory))
        }

        val currentIndex = previous.currentPlayer
        val currentPlayer = previous.players[currentIndex]
        val updatedGame = GameEngine.applyAction(currentPlayer.game, action)
        val updatedPlayers = previous.players.toMutableList()
        updatedPlayers[currentIndex] = currentPlayer.copy(game = updatedGame)

        val updatedRng = if (previous.stage == MatchStage.ACTIVE) updatedGame.rng else previous.rng
        var next = previous.copy(
            rng = updatedRng,
            players = updatedPlayers,
            history = nextHistory,
        )

        if (next.stage == MatchStage.ROUND_BONUS && updatedGame.pending.isEmpty()) {
            val nextBonusIndex = next.players.indices.firstOrNull { index ->
                index > currentIndex && next.players[index].game.pending.isNotEmpty()
            }
            next = if (nextBonusIndex != null) {
                next.copy(currentPlayer = nextBonusIndex)
            } else {
                prepareActive(next)
            }
        }
        return next
    }

    public fun replayMatch(names: List<String>, seed: Long, keys: List<String>): MatchState =
        keys.fold(createMatch(names, seed)) { match, key ->
            applyMatchAction(match, GameEngine.actionFromKey(key))
        }

    public fun getStandings(match: MatchState): List<PlayerStanding> {
        val sorted = match.players
            .mapIndexed { index, player ->
                val score = GameEngine.getScore(player.game)
                PlayerStanding(
                    index = index,
                    name = player.name,
                    score = score,
                    bestColor = score.bestColorScore,
                    rank = 0,
                    position = 0,
                )
            }
            .sortedWith(
                compareByDescending<PlayerStanding> { it.score.total }
                    .thenByDescending { it.bestColor }
                    .thenBy { it.index },
            )

        return sorted.mapIndexed { positionIndex, row ->
            val rank = sorted.indexOfFirst { other ->
                other.score.total == row.score.total && other.bestColor == row.bestColor
            } + 1
            row.copy(rank = rank, position = positionIndex + 1)
        }
    }

    private fun appendLog(log: List<String>, message: String): List<String> {
        val next = log + message
        return if (next.size > MAX_LOG_ENTRIES) next.drop(next.size - MAX_LOG_ENTRIES) else next
    }

    private fun prepareActive(match: MatchState): MatchState {
        val players = match.players.toMutableList()
        val activeIndex = match.activePlayer
        val active = players[activeIndex]
        val updatedGame = active.game.copy(
            role = Role.ACTIVE,
            phase = Phase.ROLL,
            rolls = 0,
            extraUsed = emptyList(),
            rng = match.rng,
            dice = active.game.dice.map { it.copy(status = DieStatus.AVAILABLE, value = 0) },
            log = appendLog(active.game.log, "Your active turn. Roll all six dice."),
        )
        players[activeIndex] = active.copy(game = updatedGame)
        return match.copy(
            stage = MatchStage.ACTIVE,
            currentPlayer = activeIndex,
            players = players,
        )
    }

    private fun preparePassive(match: MatchState, index: Int): MatchState {
        val players = match.players.toMutableList()
        val activePlayer = players[match.activePlayer]
        val target = players[index]
        val updatedGame = target.game.copy(
            role = Role.PASSIVE,
            phase = Phase.CHOOSE,
            rolls = 0,
            extraUsed = emptyList(),
            dice = activePlayer.game.dice.toList(),
            log = appendLog(target.game.log, "${activePlayer.name}’s platter: choose one die."),
        )
        players[index] = target.copy(game = updatedGame)
        return match.copy(
            stage = MatchStage.PASSIVE,
            currentPlayer = index,
            players = players,
        )
    }

    private fun finishSelection(match: MatchState): MatchState {
        val playerCount = match.players.size
        if (match.stage == MatchStage.ACTIVE) {
            return preparePassive(match, (match.activePlayer + 1) % playerCount)
        }
        val nextPassive = (match.currentPlayer + 1) % playerCount
        if (nextPassive != match.activePlayer) {
            return preparePassive(match, nextPassive)
        }
        if (match.activePlayer + 1 < playerCount) {
            return prepareActive(match.copy(activePlayer = match.activePlayer + 1))
        }
        if (match.round == match.rounds) {
            val finishedPlayers = match.players.map { player ->
                val total = GameEngine.getScore(player.game).total
                player.copy(
                    game = player.game.copy(
                        phase = Phase.OVER,
                        log = appendLog(player.game.log, "Game complete. $total points!"),
                    ),
                )
            }
            return match.copy(stage = MatchStage.OVER, players = finishedPlayers)
        }

        val advancedPlayers = match.players.map { player ->
            player.copy(game = GameEngine.startNextRound(player.game))
        }
        val nextRoundMatch = match.copy(
            round = match.round + 1,
            activePlayer = 0,
            players = advancedPlayers,
        )
        val bonusPlayer = advancedPlayers.indexOfFirst { it.game.pending.isNotEmpty() }
        return if (bonusPlayer >= 0) {
            nextRoundMatch.copy(stage = MatchStage.ROUND_BONUS, currentPlayer = bonusPlayer)
        } else {
            prepareActive(nextRoundMatch)
        }
    }
}
