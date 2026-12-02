package com.tresfute.kmp.core.engine

/**
 * Static layout, scoring tables, and reward definitions for the original Très Futé sheet.
 */
public object SheetRules {
    /**
     * 4×4 yellow grid in row-major order. `null` cells are pre-printed crosses that count toward
     * completed rows, columns, and the main diagonal.
     */
    public val YELLOW: List<Int?> = listOf(
        3, 6, 5, null,
        2, 1, null, 5,
        1, null, 2, 4,
        null, 3, 4, 6,
    )

    public val YELLOW_POINTS: List<Int> = listOf(10, 14, 16, 20)

    public val BLUE_POINTS: List<Int> = listOf(0, 1, 2, 4, 7, 11, 16, 22, 29, 37, 46, 56)

    public val GREEN_MIN: List<Int> = listOf(1, 2, 3, 4, 5, 1, 2, 3, 4, 5, 6)

    public val GREEN_POINTS: List<Int> = listOf(0, 1, 3, 6, 10, 15, 21, 28, 36, 45, 55, 66)

    public val ORANGE_MULTIPLIERS: List<Int> = listOf(1, 1, 1, 2, 1, 1, 2, 1, 2, 1, 3)

    public val YELLOW_REWARDS: List<Reward> = listOf(
        Reward.BonusReward(Bonus(BonusTarget.BLUE)),
        Reward.BonusReward(Bonus(BonusTarget.ORANGE, value = 4)),
        Reward.BonusReward(Bonus(BonusTarget.GREEN)),
        Reward.Fox,
    )

    public val BLUE_ROW_REWARDS: List<Reward> = listOf(
        Reward.BonusReward(Bonus(BonusTarget.ORANGE, value = 5)),
        Reward.BonusReward(Bonus(BonusTarget.YELLOW)),
        Reward.Fox,
    )

    public val BLUE_COL_REWARDS: List<Reward> = listOf(
        Reward.Reroll,
        Reward.BonusReward(Bonus(BonusTarget.GREEN)),
        Reward.BonusReward(Bonus(BonusTarget.PURPLE, value = 6)),
        Reward.Extra,
    )

    public val GREEN_REWARDS: Map<Int, Reward> = mapOf(
        3 to Reward.Extra,
        5 to Reward.BonusReward(Bonus(BonusTarget.BLUE)),
        6 to Reward.Fox,
        8 to Reward.BonusReward(Bonus(BonusTarget.PURPLE, value = 6)),
        9 to Reward.Reroll,
    )

    public val ORANGE_REWARDS: Map<Int, Reward> = mapOf(
        2 to Reward.Reroll,
        4 to Reward.BonusReward(Bonus(BonusTarget.YELLOW)),
        5 to Reward.Extra,
        7 to Reward.Fox,
        9 to Reward.BonusReward(Bonus(BonusTarget.PURPLE, value = 6)),
    )

    public val PURPLE_REWARDS: Map<Int, Reward> = mapOf(
        2 to Reward.Reroll,
        3 to Reward.BonusReward(Bonus(BonusTarget.BLUE)),
        4 to Reward.Extra,
        5 to Reward.BonusReward(Bonus(BonusTarget.YELLOW)),
        6 to Reward.Fox,
        7 to Reward.Reroll,
        8 to Reward.BonusReward(Bonus(BonusTarget.GREEN)),
        9 to Reward.BonusReward(Bonus(BonusTarget.ORANGE, value = 6)),
        10 to Reward.Extra,
    )

    internal val BLUE_ROWS: List<List<Int>> = listOf(
        listOf(2, 3, 4),
        listOf(5, 6, 7, 8),
        listOf(9, 10, 11, 12),
    )

    internal val BLUE_COLS: List<List<Int>> = listOf(
        listOf(5, 9),
        listOf(2, 6, 10),
        listOf(3, 7, 11),
        listOf(4, 8, 12),
    )
}
