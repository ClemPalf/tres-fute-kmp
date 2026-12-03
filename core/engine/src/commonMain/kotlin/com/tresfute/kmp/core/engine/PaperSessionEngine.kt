package com.tresfute.kmp.core.engine

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * Single recorded physical tabletop event. For rolls and rerolls, [dice] stores the physical values
 * (`1..6`) rolled for every currently available die.
 */
@Serializable
public data class PaperEvent(
    public val action: Action,
    public val dice: Map<DieColor, Int>? = null,
)

/**
 * Complete three-player paper companion session with persistent undo history.
 */
public data class PaperSession(
    public val initial: MatchState,
    public val events: List<PaperEvent>,
    public val match: MatchState,
) {
    public val canUndo: Boolean
        get() = events.isNotEmpty()
}

@Serializable
public data class PaperBackup(
    public val version: Int = 1,
    public val format: String = FORMAT_ID,
    public val initial: MatchState,
    public val events: List<PaperEvent>,
) {
    public companion object {
        public const val FORMAT_ID: String = "tres-fute-paper"
    }
}

/**
 * Pure session manager for three-player paper games, including strict physical-dice validation,
 * persistent undo replay, and JSON backup import/export compatible with the web paper companion.
 */
public object PaperSessionEngine {
    private const val MAX_EVENTS: Int = 5000
    private const val MAX_LOG_ENTRIES: Int = 80

    @OptIn(ExperimentalSerializationApi::class)
    public val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        prettyPrint = true
        classDiscriminator = "type"
    }

    public fun createSession(names: List<String>, seed: Long = 1L): PaperSession {
        require(names.size == 3) { "The paper companion supports exactly three players." }
        val match = MatchEngine.createMatch(names, seed)
        return PaperSession(initial = match, events = emptyList(), match = match)
    }

    public fun validatePaperMatch(match: MatchState) {
        require(
            match.version == 1 &&
                match.mode == "multiplayer" &&
                match.rounds == 5 &&
                match.round in 1..5 &&
                match.currentPlayer in 0..2 &&
                match.activePlayer in 0..2 &&
                match.players.size == 3,
        ) {
            "A complete three-player game is required."
        }
        for (player in match.players) {
            val g = player.game
            require(
                player.name.trim().isNotEmpty() &&
                    player.name.length <= 24 &&
                    g.version == 1 &&
                    g.round == match.round &&
                    g.rolls in 0..3 &&
                    g.sheet.yellow.size == 16 &&
                    g.sheet.blue.size == 11 &&
                    g.sheet.green in 0..11 &&
                    g.sheet.orange.size <= 11 &&
                    g.sheet.orange.all { it in 1..18 } &&
                    g.sheet.purple.size <= 11 &&
                    g.sheet.purple.all { it in 1..6 } &&
                    g.rerolls in 0..100 &&
                    g.extras in 0..100 &&
                    g.foxes in 0..100 &&
                    g.dice.size == 6 &&
                    g.dice.map { it.color }.distinct().size == 6 &&
                    g.dice.all { it.value in 0..6 } &&
                    g.pending.size <= 50 &&
                    g.pending.all { it.value == null || it.value in 1..6 },
            ) {
                "The imported game contains an invalid player sheet or turn."
            }
        }
        require(match.players.map { it.name.lowercase() }.distinct().size == 3) {
            "Player names must be different."
        }
        MatchEngine.getMatchLegalActions(match)
    }

    public fun applyPaperAction(
        session: PaperSession,
        action: Action,
        dice: Map<DieColor, Int>? = null,
    ): PaperSession {
        val event = PaperEvent(action = action, dice = dice)
        val nextMatch = applyEvent(session.match, event)
        return session.copy(
            events = session.events + event,
            match = nextMatch,
        )
    }

    public fun undoPaperAction(session: PaperSession): PaperSession {
        if (session.events.isEmpty()) return session
        val remaining = session.events.dropLast(1)
        val rebuilt = remaining.fold(session.initial, ::applyEvent)
        return session.copy(events = remaining, match = rebuilt)
    }

    public fun toBackup(session: PaperSession): PaperBackup = PaperBackup(
        version = 1,
        format = PaperBackup.FORMAT_ID,
        initial = session.initial,
        events = session.events,
    )

    public fun encodeBackup(session: PaperSession): String = json.encodeToString(toBackup(session))

    public fun restoreSession(rawJson: String): PaperSession {
        val root = try {
            json.parseToJsonElement(rawJson)
        } catch (error: Throwable) {
            throw IllegalArgumentException("Choose a saved paper game or a three-player state export.", error)
        }
        val obj = root as? JsonObject
            ?: throw IllegalArgumentException("Choose a saved paper game or a three-player state export.")

        val format = (obj["format"] as? JsonPrimitive)?.content
        if (format == PaperBackup.FORMAT_ID) {
            val backup = json.decodeFromJsonElement<PaperBackup>(obj)
            require(backup.version == 1 && backup.events.size <= MAX_EVENTS) {
                "Invalid paper game save."
            }
            validatePaperMatch(backup.initial)
            val match = backup.events.fold(backup.initial, ::applyEvent)
            validatePaperMatch(match)
            return PaperSession(initial = backup.initial, events = backup.events, match = match)
        }

        val stateObj = obj["state"] as? JsonObject
        val candidate = obj["match"] ?: stateObj?.get("match") ?: stateObj ?: obj
        val candidateObj = candidate as? JsonObject
            ?: throw IllegalArgumentException("Choose a saved paper game or a three-player state export.")

        if ("players" in candidateObj && (candidateObj["mode"] as? JsonPrimitive)?.content == "multiplayer") {
            val match = json.decodeFromJsonElement<MatchState>(candidateObj)
            validatePaperMatch(match)
            return PaperSession(initial = match, events = emptyList(), match = match)
        }

        throw IllegalArgumentException("Choose a three-player paper backup or complete three-player state export.")
    }

    private fun applyEvent(previous: MatchState, event: PaperEvent): MatchState {
        val legal = MatchEngine.getMatchLegalActions(previous)
        val key = GameEngine.actionKey(event.action)
        require(legal.any { GameEngine.actionKey(it) == key }) {
            "This move is not legal in the recorded game."
        }
        val isRolling = event.action == Action.Roll || event.action == Action.Reroll
        val availableDice = previous.players[previous.currentPlayer].game.dice
            .filter { it.status == DieStatus.AVAILABLE }

        if (isRolling) {
            val entered = event.dice
            require(
                entered != null &&
                    entered.size == availableDice.size &&
                    availableDice.all { die -> entered[die.color]?.let { it in 1..6 } == true },
            ) {
                "Enter a value from 1 to 6 for each die being rolled."
            }
        } else {
            require(event.dice == null) {
                "Dice can only change when recording a roll or reroll."
            }
        }

        val next = MatchEngine.applyMatchAction(previous, event.action)
        if (!isRolling) return next

        val entered = requireNotNull(event.dice)
        val actorIndex = previous.currentPlayer
        val actor = next.players[actorIndex]
        val updatedDice = actor.game.dice.map { die ->
            if (die.status == DieStatus.AVAILABLE) {
                die.copy(value = requireNotNull(entered[die.color]))
            } else {
                die
            }
        }
        val rollSummary = "Paper roll: " + availableDice.joinToString(" · ") { die ->
            "${die.color.wireName} ${entered[die.color]}"
        }
        val updatedLog = (actor.game.log + rollSummary).let { log ->
            if (log.size > MAX_LOG_ENTRIES) log.drop(log.size - MAX_LOG_ENTRIES) else log
        }
        val updatedPlayers = next.players.toMutableList()
        updatedPlayers[actorIndex] = actor.copy(
            game = actor.game.copy(dice = updatedDice, log = updatedLog),
        )
        return next.copy(players = updatedPlayers)
    }
}
