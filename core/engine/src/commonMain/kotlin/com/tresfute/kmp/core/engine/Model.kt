package com.tresfute.kmp.core.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The five colored scoring areas on the original Très Futé sheet, in canonical catalog order.
 */
@Serializable
public enum class Area(public val wireName: String, public val displayName: String) {
    @SerialName("yellow")
    YELLOW("yellow", "Yellow"),

    @SerialName("blue")
    BLUE("blue", "Blue"),

    @SerialName("green")
    GREEN("green", "Green"),

    @SerialName("orange")
    ORANGE("orange", "Orange"),

    @SerialName("purple")
    PURPLE("purple", "Purple"),
    ;

    public companion object {
        public fun fromWireName(name: String): Area =
            entries.firstOrNull { it.wireName == name }
                ?: throw IllegalArgumentException("Unknown area: $name")
    }
}

/**
 * The six dice colors in canonical catalog order (the five areas followed by the wild white die).
 */
@Serializable
public enum class DieColor(public val wireName: String, public val displayName: String) {
    @SerialName("yellow")
    YELLOW("yellow", "Yellow"),

    @SerialName("blue")
    BLUE("blue", "Blue"),

    @SerialName("green")
    GREEN("green", "Green"),

    @SerialName("orange")
    ORANGE("orange", "Orange"),

    @SerialName("purple")
    PURPLE("purple", "Purple"),

    @SerialName("white")
    WHITE("white", "White"),
    ;

    public fun toAreaOrNull(): Area? = when (this) {
        YELLOW -> Area.YELLOW
        BLUE -> Area.BLUE
        GREEN -> Area.GREEN
        ORANGE -> Area.ORANGE
        PURPLE -> Area.PURPLE
        WHITE -> null
    }

    public companion object {
        public fun fromWireName(name: String): DieColor =
            entries.firstOrNull { it.wireName == name }
                ?: throw IllegalArgumentException("Unknown die color: $name")
    }
}

@Serializable
public enum class DieStatus(public val wireName: String) {
    @SerialName("available")
    AVAILABLE("available"),

    @SerialName("kept")
    KEPT("kept"),

    @SerialName("platter")
    PLATTER("platter"),
}

@Serializable
public enum class Phase(public val wireName: String) {
    @SerialName("roll")
    ROLL("roll"),

    @SerialName("choose")
    CHOOSE("choose"),

    @SerialName("extra")
    EXTRA("extra"),

    @SerialName("over")
    OVER("over"),
}

@Serializable
public enum class Role(public val wireName: String) {
    @SerialName("active")
    ACTIVE("active"),

    @SerialName("passive")
    PASSIVE("passive"),
}

@Serializable
public enum class BonusTarget(public val wireName: String) {
    @SerialName("any")
    ANY("any"),

    @SerialName("yellow")
    YELLOW("yellow"),

    @SerialName("blue")
    BLUE("blue"),

    @SerialName("green")
    GREEN("green"),

    @SerialName("orange")
    ORANGE("orange"),

    @SerialName("purple")
    PURPLE("purple"),
    ;

    public fun toAreaOrNull(): Area? = when (this) {
        ANY -> null
        YELLOW -> Area.YELLOW
        BLUE -> Area.BLUE
        GREEN -> Area.GREEN
        ORANGE -> Area.ORANGE
        PURPLE -> Area.PURPLE
    }

    public companion object {
        public fun fromArea(area: Area): BonusTarget = when (area) {
            Area.YELLOW -> YELLOW
            Area.BLUE -> BLUE
            Area.GREEN -> GREEN
            Area.ORANGE -> ORANGE
            Area.PURPLE -> PURPLE
        }
    }
}

@Serializable
public data class Bonus(
    public val area: BonusTarget,
    public val value: Int? = null,
)

public sealed interface Reward {
    public data object Reroll : Reward
    public data object Extra : Reward
    public data object Fox : Reward
    public data class BonusReward(public val bonus: Bonus) : Reward
}

@Serializable
public data class Die(
    public val color: DieColor,
    public val value: Int,
    public val status: DieStatus,
)

@Serializable
public data class Sheet(
    public val yellow: List<Boolean>,
    public val blue: List<Boolean>,
    public val green: Int,
    public val orange: List<Int>,
    public val purple: List<Int>,
)

@Serializable
public data class GameState(
    public val version: Int = 1,
    public val seed: Long,
    public val rng: Long,
    public val round: Int,
    public val role: Role,
    public val phase: Phase,
    public val rolls: Int,
    public val dice: List<Die>,
    public val sheet: Sheet,
    public val rerolls: Int,
    public val extras: Int,
    public val extraUsed: List<DieColor>,
    public val foxes: Int,
    public val pending: List<Bonus>,
    public val claimed: List<String>,
    public val log: List<String>,
    public val history: List<String>,
)

@Serializable
public sealed interface Action {
    @Serializable
    @SerialName("place")
    public data class Place(
        public val die: DieColor,
        public val area: Area,
        public val cell: Int,
    ) : Action

    @Serializable
    @SerialName("bonus")
    public data class BonusMove(
        public val area: Area,
        public val cell: Int,
    ) : Action

    @Serializable
    @SerialName("roll")
    public data object Roll : Action

    @Serializable
    @SerialName("reroll")
    public data object Reroll : Action

    @Serializable
    @SerialName("pass")
    public data object Pass : Action

    @Serializable
    @SerialName("finish")
    public data object Finish : Action
}

@Serializable
public data class Score(
    public val yellow: Int,
    public val blue: Int,
    public val green: Int,
    public val orange: Int,
    public val purple: Int,
    public val foxes: Int,
    public val total: Int,
) {
    public fun pointsFor(area: Area): Int = when (area) {
        Area.YELLOW -> yellow
        Area.BLUE -> blue
        Area.GREEN -> green
        Area.ORANGE -> orange
        Area.PURPLE -> purple
    }

    public val lowestColorScore: Int
        get() = minOf(yellow, blue, green, orange, purple)

    public val bestColorScore: Int
        get() = maxOf(yellow, blue, green, orange, purple)
}

@Serializable
public enum class MatchStage(public val wireName: String) {
    @SerialName("active")
    ACTIVE("active"),

    @SerialName("passive")
    PASSIVE("passive"),

    @SerialName("round-bonus")
    ROUND_BONUS("round-bonus"),

    @SerialName("over")
    OVER("over"),
}

@Serializable
public data class MatchPlayer(
    public val name: String,
    public val game: GameState,
)

@Serializable
public data class MatchState(
    public val version: Int = 1,
    public val mode: String = "multiplayer",
    public val seed: Long,
    public val rng: Long,
    public val players: List<MatchPlayer>,
    public val round: Int,
    public val rounds: Int,
    public val activePlayer: Int,
    public val currentPlayer: Int,
    public val stage: MatchStage,
    public val history: List<String>,
)

public data class PlayerStanding(
    public val index: Int,
    public val name: String,
    public val score: Score,
    public val bestColor: Int,
    public val rank: Int,
    public val position: Int,
)
