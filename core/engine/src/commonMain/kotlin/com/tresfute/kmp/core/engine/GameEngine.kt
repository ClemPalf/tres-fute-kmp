package com.tresfute.kmp.core.engine

import kotlin.math.floor

/**
 * Pure, deterministic single-sheet Très Futé rules engine and fixed 214-action catalog.
 */
public object GameEngine {
    public const val ACTION_COUNT: Int = 214
    public const val ROLL_ACTION_ID: Int = 210
    public const val REROLL_ACTION_ID: Int = 211
    public const val PASS_ACTION_ID: Int = 212
    public const val FINISH_ACTION_ID: Int = 213

    private const val MAX_LOG_ENTRIES: Int = 80

    /**
     * Stable 214-action catalog shared by the rules engine, replay format, and neural solver.
     */
    public val ACTION_CATALOG: List<Action> = buildList(ACTION_COUNT) {
        for (die in DieColor.entries) {
            for (area in Area.entries) {
                val cellCount = cellCountFor(area)
                for (cell in 0 until cellCount) {
                    add(Action.Place(die = die, area = area, cell = cell))
                }
            }
        }
        for (area in Area.entries) {
            val cellCount = cellCountFor(area)
            for (cell in 0 until cellCount) {
                add(Action.BonusMove(area = area, cell = cell))
            }
        }
        add(Action.Roll)
        add(Action.Reroll)
        add(Action.Pass)
        add(Action.Finish)
    }

    private val ACTION_INDEX_BY_KEY: Map<String, Int> =
        ACTION_CATALOG.withIndex().associate { (index, action) -> actionKey(action) to index }

    private val ACTION_BY_KEY: Map<String, Action> =
        ACTION_CATALOG.associateBy(::actionKey)

    private fun cellCountFor(area: Area): Int = when (area) {
        Area.YELLOW -> 16
        Area.BLUE -> 11
        Area.GREEN, Area.ORANGE, Area.PURPLE -> 1
    }

    public fun createGame(seed: Long = 1L): GameState {
        val normalizedSeed = XorShift32.normalizeSeed(seed)
        return GameState(
            version = 1,
            seed = normalizedSeed,
            rng = XorShift32.initialRng(normalizedSeed),
            round = 1,
            role = Role.ACTIVE,
            phase = Phase.ROLL,
            rolls = 0,
            dice = DieColor.entries.map { color -> Die(color = color, value = 0, status = DieStatus.AVAILABLE) },
            sheet = Sheet(
                yellow = SheetRules.YELLOW.map { it == null },
                blue = List(11) { false },
                green = 0,
                orange = emptyList(),
                purple = emptyList(),
            ),
            rerolls = 1,
            extras = 0,
            extraUsed = emptyList(),
            foxes = 0,
            pending = emptyList(),
            claimed = emptyList(),
            log = listOf("Your first round. Roll the dice!"),
            history = emptyList(),
        )
    }

    public fun getScore(state: GameState): Score {
        val sheet = state.sheet
        var yellow = 0
        for (col in 0 until 4) {
            val colComplete = (0 until 4).all { row -> sheet.yellow[row * 4 + col] }
            if (colComplete) yellow += SheetRules.YELLOW_POINTS[col]
        }
        val blue = SheetRules.BLUE_POINTS[sheet.blue.count { it }]
        val green = SheetRules.GREEN_POINTS[sheet.green]
        val orange = sheet.orange.sum()
        val purple = sheet.purple.sum()
        val foxes = state.foxes * minOf(yellow, blue, green, orange, purple)
        return Score(
            yellow = yellow,
            blue = blue,
            green = green,
            orange = orange,
            purple = purple,
            foxes = foxes,
            total = yellow + blue + green + orange + purple + foxes,
        )
    }

    public fun actionKey(action: Action): String = when (action) {
        is Action.Place -> "place:${action.die.wireName}:${action.area.wireName}:${action.cell}"
        is Action.BonusMove -> "bonus:${action.area.wireName}:${action.cell}"
        Action.Roll -> "roll"
        Action.Reroll -> "reroll"
        Action.Pass -> "pass"
        Action.Finish -> "finish"
    }

    public fun actionFromKey(key: String): Action =
        ACTION_BY_KEY[key] ?: throw IllegalArgumentException("Unknown action key: $key")

    public fun actionId(action: Action): Int = ACTION_INDEX_BY_KEY[actionKey(action)] ?: -1

    public fun getLegalActions(state: GameState): List<Action> {
        if (state.phase == Phase.OVER) return emptyList()
        if (state.pending.isNotEmpty()) return bonusActions(state, state.pending.first())
        if (state.phase == Phase.ROLL) return listOf(Action.Roll)
        if (state.phase == Phase.EXTRA) {
            val moves = if (state.extras > 0) {
                placements(state, DieColor.entries.filter { it !in state.extraUsed })
            } else {
                emptyList()
            }
            return moves + Action.Finish
        }

        val targetStatus = if (state.role == Role.ACTIVE) DieStatus.AVAILABLE else DieStatus.PLATTER
        var candidates = state.dice.filter { it.status == targetStatus }.map { it.color }
        var moves = placements(state, candidates)
        if (state.role == Role.PASSIVE && moves.isEmpty()) {
            candidates = state.dice.filter { it.status == DieStatus.KEPT }.map { it.color }
            moves = placements(state, candidates)
        }
        return buildList {
            addAll(moves)
            if (state.role == Role.ACTIVE && state.rerolls > 0) add(Action.Reroll)
            if (moves.isEmpty()) add(Action.Pass)
        }
    }

    public fun getActionMask(state: GameState): BooleanArray {
        val mask = BooleanArray(ACTION_COUNT)
        for (action in getLegalActions(state)) {
            mask[actionId(action)] = true
        }
        return mask
    }

    public fun startNextRound(previous: GameState): GameState {
        require(previous.round < 6 && previous.pending.isEmpty()) { "Cannot advance this round." }
        val mutable = MutableGame(previous)
        mutable.resetTurn()
        mutable.role = Role.ACTIVE
        mutable.advanceRound()
        mutable.resolveBonuses()
        return mutable.toImmutable()
    }

    public fun applyAction(previous: GameState, action: Action): GameState {
        val key = actionKey(action)
        val legal = getLegalActions(previous)
        require(legal.any { actionKey(it) == key }) { "Illegal action: $key" }

        val mutable = MutableGame(previous)
        mutable.history.add(key)
        when (action) {
            Action.Roll -> mutable.roll(reroll = false)
            Action.Reroll -> {
                mutable.rerolls -= 1
                mutable.roll(reroll = true)
            }

            Action.Pass -> {
                mutable.note("No legal placement. This selection is skipped.")
                if (mutable.role == Role.PASSIVE) {
                    mutable.phase = Phase.EXTRA
                } else {
                    mutable.endActiveSelection()
                }
            }

            Action.Finish -> mutable.nextTurn()

            is Action.BonusMove -> {
                val bonus = mutable.pending.removeAt(0)
                mutable.note("Free ${action.area.wireName} mark placed.")
                mutable.mark(action.area, action.cell, bonus.value ?: 6)
            }

            is Action.Place -> {
                val value = valueFor(mutable.dice, action.die, action.area)
                val dieValue = mutable.dice.first { it.color == action.die }.value
                val blueSuffix = if (action.area == Area.BLUE) " $value" else ""
                mutable.note("${action.die.displayName} $dieValue → ${action.area.wireName}$blueSuffix.")
                mutable.mark(action.area, action.cell, value)
                if (mutable.phase == Phase.EXTRA) {
                    mutable.extras -= 1
                    mutable.extraUsed.add(action.die)
                } else if (mutable.role == Role.PASSIVE) {
                    mutable.phase = Phase.EXTRA
                } else {
                    val selectedIndex = mutable.dice.indexOfFirst { it.color == action.die }
                    val selected = mutable.dice[selectedIndex]
                    mutable.dice[selectedIndex] = selected.copy(status = DieStatus.KEPT)
                    for (i in mutable.dice.indices) {
                        val die = mutable.dice[i]
                        if (die.status == DieStatus.AVAILABLE && die.value < selected.value) {
                            mutable.dice[i] = die.copy(status = DieStatus.PLATTER)
                        }
                    }
                    mutable.endActiveSelection()
                }
            }
        }
        mutable.resolveBonuses()
        return mutable.toImmutable()
    }

    public fun replay(seed: Long, keys: List<String>): GameState =
        keys.fold(createGame(seed)) { state, key ->
            applyAction(state, actionFromKey(key))
        }

    internal fun targets(sheet: Sheet, area: Area, value: Int?): List<Int> = when (area) {
        Area.YELLOW -> SheetRules.YELLOW.indices.filter { cell ->
            !sheet.yellow[cell] && (value == null || value == SheetRules.YELLOW[cell])
        }

        Area.BLUE -> sheet.blue.indices.filter { cell ->
            !sheet.blue[cell] && (value == null || cell + 2 == value)
        }

        Area.GREEN -> if (sheet.green < 11 && (value == null || value >= SheetRules.GREEN_MIN[sheet.green])) {
            listOf(0)
        } else {
            emptyList()
        }

        Area.ORANGE -> if (sheet.orange.size < 11) listOf(0) else emptyList()

        Area.PURPLE -> {
            val previous = sheet.purple.lastOrNull() ?: 0
            if (sheet.purple.size < 11 && value != null && (previous == 6 || value > previous)) {
                listOf(0)
            } else {
                emptyList()
            }
        }
    }

    private fun bonusActions(state: GameState, bonus: Bonus): List<Action> {
        val areas = if (bonus.area == BonusTarget.ANY) {
            Area.entries
        } else {
            listOf(requireNotNull(bonus.area.toAreaOrNull()))
        }
        return areas.flatMap { area ->
            val effectiveValue = if (area == Area.ORANGE || area == Area.PURPLE) bonus.value ?: 6 else bonus.value
            targets(state.sheet, area, effectiveValue).map { cell -> Action.BonusMove(area = area, cell = cell) }
        }
    }

    private fun valueFor(dice: List<Die>, color: DieColor, area: Area): Int =
        if (area == Area.BLUE) {
            dice.first { it.color == DieColor.BLUE }.value + dice.first { it.color == DieColor.WHITE }.value
        } else {
            dice.first { it.color == color }.value
        }

    private fun placements(state: GameState, colors: List<DieColor>): List<Action> =
        colors.flatMap { color ->
            val areas = if (color == DieColor.WHITE) Area.entries else listOf(requireNotNull(color.toAreaOrNull()))
            areas.flatMap { area ->
                targets(state.sheet, area, valueFor(state.dice, color, area)).map { cell ->
                    Action.Place(die = color, area = area, cell = cell)
                }
            }
        }

    private class MutableGame(source: GameState) {
        val version: Int = source.version
        val seed: Long = source.seed
        var rng: Long = source.rng
        var round: Int = source.round
        var role: Role = source.role
        var phase: Phase = source.phase
        var rolls: Int = source.rolls
        val dice: MutableList<Die> = source.dice.toMutableList()
        val yellow: MutableList<Boolean> = source.sheet.yellow.toMutableList()
        val blue: MutableList<Boolean> = source.sheet.blue.toMutableList()
        var green: Int = source.sheet.green
        val orange: MutableList<Int> = source.sheet.orange.toMutableList()
        val purple: MutableList<Int> = source.sheet.purple.toMutableList()
        var rerolls: Int = source.rerolls
        var extras: Int = source.extras
        val extraUsed: MutableList<DieColor> = source.extraUsed.toMutableList()
        var foxes: Int = source.foxes
        val pending: MutableList<Bonus> = source.pending.toMutableList()
        val claimed: MutableList<String> = source.claimed.toMutableList()
        val log: MutableList<String> = source.log.toMutableList()
        val history: MutableList<String> = source.history.toMutableList()

        private fun currentSheet(): Sheet = Sheet(
            yellow = yellow,
            blue = blue,
            green = green,
            orange = orange,
            purple = purple,
        )

        fun random(): Double {
            rng = XorShift32.nextState(rng)
            return XorShift32.toUnitDouble(rng)
        }

        fun note(message: String) {
            log.add(message)
            if (log.size > MAX_LOG_ENTRIES) log.removeAt(0)
        }

        fun reward(key: String, item: Reward, complete: Boolean = true) {
            if (!complete || key in claimed) return
            claimed.add(key)
            when (item) {
                Reward.Reroll -> {
                    rerolls += 1
                    note("Bonus: one reroll earned.")
                }

                Reward.Extra -> {
                    extras += 1
                    note("Bonus: one extra die earned.")
                }

                Reward.Fox -> {
                    foxes += 1
                    note("A fox joined your sheet!")
                }

                is Reward.BonusReward -> {
                    pending.add(item.bonus)
                    note("Bonus: ${item.bonus.area.wireName} ${item.bonus.value ?: "free mark"}.")
                }
            }
        }

        fun mark(area: Area, cell: Int, value: Int) {
            when (area) {
                Area.YELLOW -> {
                    yellow[cell] = true
                    SheetRules.YELLOW_REWARDS.forEachIndexed { row, item ->
                        val rowComplete = (0 until 4).all { col -> yellow[row * 4 + col] }
                        reward("yellow-row-$row", item, rowComplete)
                    }
                    val diagonalComplete = listOf(0, 5, 10, 15).all { yellow[it] }
                    reward("yellow-diagonal", Reward.Extra, diagonalComplete)
                }

                Area.BLUE -> {
                    blue[cell] = true
                    SheetRules.BLUE_ROWS.forEachIndexed { row, numbers ->
                        reward("blue-row-$row", SheetRules.BLUE_ROW_REWARDS[row], numbers.all { blue[it - 2] })
                    }
                    SheetRules.BLUE_COLS.forEachIndexed { col, numbers ->
                        reward("blue-col-$col", SheetRules.BLUE_COL_REWARDS[col], numbers.all { blue[it - 2] })
                    }
                }

                Area.GREEN -> {
                    val index = green
                    green += 1
                    SheetRules.GREEN_REWARDS[index]?.let { reward("green-$index", it) }
                }

                Area.ORANGE -> {
                    val index = orange.size
                    orange.add(value * SheetRules.ORANGE_MULTIPLIERS[index])
                    SheetRules.ORANGE_REWARDS[index]?.let { reward("orange-$index", it) }
                }

                Area.PURPLE -> {
                    val index = purple.size
                    purple.add(value)
                    SheetRules.PURPLE_REWARDS[index]?.let { reward("purple-$index", it) }
                }
            }
        }

        fun resolveBonuses() {
            while (pending.isNotEmpty()) {
                val bonus = pending.first()
                val sheet = currentSheet()
                val areas = if (bonus.area == BonusTarget.ANY) {
                    Area.entries
                } else {
                    listOf(requireNotNull(bonus.area.toAreaOrNull()))
                }
                val hasTargets = areas.any { area ->
                    val effectiveValue =
                        if (area == Area.ORANGE || area == Area.PURPLE) bonus.value ?: 6 else bonus.value
                    targets(sheet, area, effectiveValue).isNotEmpty()
                }
                if (!hasTargets) {
                    pending.removeAt(0)
                    continue
                }
                if (bonus.area == BonusTarget.ANY ||
                    bonus.area == BonusTarget.YELLOW ||
                    bonus.area == BonusTarget.BLUE
                ) {
                    break
                }
                pending.removeAt(0)
                mark(requireNotNull(bonus.area.toAreaOrNull()), 0, bonus.value ?: 6)
            }
        }

        fun endActiveSelection() {
            if (rolls >= 3 || dice.none { it.status == DieStatus.AVAILABLE }) {
                phase = Phase.EXTRA
                for (i in dice.indices) {
                    if (dice[i].status == DieStatus.AVAILABLE) {
                        dice[i] = dice[i].copy(status = DieStatus.PLATTER)
                    }
                }
            } else {
                phase = Phase.ROLL
            }
        }

        fun roll(reroll: Boolean) {
            for (i in dice.indices) {
                if (dice[i].status == DieStatus.AVAILABLE) {
                    val value = 1 + floor(random() * 6.0).toInt()
                    dice[i] = dice[i].copy(value = value)
                }
            }
            if (!reroll) rolls += 1
            if (role == Role.PASSIVE) {
                val ranked = dice.indices
                    .map { index -> Pair(index, random()) }
                    .sortedWith(compareBy<Pair<Int, Double>> { dice[it.first].value }.thenBy { it.second })
                ranked.forEachIndexed { rank, (dieIndex, _) ->
                    val status = if (rank < 3) DieStatus.PLATTER else DieStatus.KEPT
                    dice[dieIndex] = dice[dieIndex].copy(status = status)
                }
            }
            phase = Phase.CHOOSE
            note(
                if (role == Role.PASSIVE) {
                    "Silver platter: choose one of the three lowest dice."
                } else {
                    "Roll $rolls: choose a die, then mark your sheet."
                },
            )
        }

        fun resetTurn() {
            extraUsed.clear()
            rolls = 0
            phase = Phase.ROLL
            for (i in dice.indices) {
                dice[i] = dice[i].copy(status = DieStatus.AVAILABLE, value = 0)
            }
        }

        fun advanceRound() {
            round += 1
            if (round == 2) extras += 1
            if (round == 3) rerolls += 1
            if (round == 4) pending.add(Bonus(BonusTarget.ANY))
            note(
                "Round $round. " +
                    if (round == 4) "Choose your free round bonus." else "A fresh set of dice awaits.",
            )
        }

        fun nextTurn() {
            if (role == Role.PASSIVE && round == 6) {
                phase = Phase.OVER
                note("Game complete. ${getScore(toImmutable()).total} points!")
                return
            }
            resetTurn()
            if (role == Role.ACTIVE) {
                role = Role.PASSIVE
                note("Your passive turn. Roll for the silver platter.")
            } else {
                role = Role.ACTIVE
                advanceRound()
            }
        }

        fun toImmutable(): GameState = GameState(
            version = version,
            seed = seed,
            rng = rng,
            round = round,
            role = role,
            phase = phase,
            rolls = rolls,
            dice = dice.toList(),
            sheet = Sheet(
                yellow = yellow.toList(),
                blue = blue.toList(),
                green = green,
                orange = orange.toList(),
                purple = purple.toList(),
            ),
            rerolls = rerolls,
            extras = extras,
            extraUsed = extraUsed.toList(),
            foxes = foxes,
            pending = pending.toList(),
            claimed = claimed.toList(),
            log = log.toList(),
            history = history.toList(),
        )
    }
}
