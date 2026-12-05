package com.tresfute.kmp.feature.companion.presentation

import com.tresfute.kmp.core.engine.Action
import com.tresfute.kmp.core.engine.Area
import com.tresfute.kmp.core.engine.BonusTarget
import com.tresfute.kmp.core.engine.DieColor
import com.tresfute.kmp.core.engine.DieStatus
import com.tresfute.kmp.core.engine.MatchState
import com.tresfute.kmp.core.engine.Phase
import com.tresfute.kmp.core.engine.Role
import com.tresfute.kmp.core.engine.SheetRules

/**
 * Formats engine actions and turn prompts into concise tabletop instructions.
 */
public object ActionFormatter {

    public fun describeAction(action: Action, match: MatchState): String {
        val game = match.players[match.currentPlayer].game
        return when (action) {
            Action.Roll -> "Roll the physical dice, then enter their values"
            Action.Reroll -> "Spend a reroll and enter the new dice values"
            Action.Finish -> "Finish this player’s turn"
            Action.Pass -> "Skip this selection — no legal placement"
            is Action.BonusMove -> {
                val area = action.area.displayName
                val location = locationLabel(action.area, action.cell, game.sheet.green, game.sheet.orange.size, game.sheet.purple.size)
                "Free $area mark · $location"
            }

            is Action.Place -> {
                val area = action.area.displayName
                val location = locationLabel(action.area, action.cell, game.sheet.green, game.sheet.orange.size, game.sheet.purple.size)
                val dieValue = game.dice.first { it.color == action.die }.value
                val prefix = if (game.phase == Phase.EXTRA) "Spend +1: " else ""
                val multiplier = if (action.area == Area.ORANGE) {
                    SheetRules.ORANGE_MULTIPLIERS[game.sheet.orange.size]
                } else {
                    1
                }
                val multSuffix = if (multiplier > 1) " (×$multiplier = ${dieValue * multiplier})" else ""
                "$prefix${action.die.displayName} $dieValue → $area · $location$multSuffix"
            }
        }
    }

    public fun describePromptAndInstruction(state: CompanionUiState): Pair<String, String> {
        if (state.isReviewingOtherPlayer) {
            return "${state.viewedPlayer.name}’s sheet" to
                "You’re viewing another sheet. Return to ${state.currentPlayer.name}’s turn to keep playing."
        }

        val game = state.viewedGame
        if (game.pending.isNotEmpty()) {
            val bonus = game.pending.first()
            val instruction = if (bonus.area == BonusTarget.ANY) {
                "Round 4 bonus: mark yellow, blue, or green, or enter a 6 in orange or purple."
            } else {
                "Choose a highlighted ${bonus.area.wireName} space for your free mark."
            }
            return "A bonus for your brilliance." to instruction
        }

        return when (game.phase) {
            Phase.ROLL -> {
                val remaining = game.dice.count { it.status == DieStatus.AVAILABLE }
                val instruction = if (game.rolls > 0) {
                    val noun = if (remaining == 1) "die" else "dice"
                    "Roll the $remaining remaining physical $noun, then enter the new values."
                } else {
                    "Roll all six physical dice, then enter their values here."
                }
                "A little luck. A clever choice." to instruction
            }

            Phase.CHOOSE -> {
                val selected = state.selectedDie
                val prompt = when {
                    selected != null -> "${selected.displayName} die selected."
                    game.role == Role.PASSIVE -> "A little silver lining."
                    else -> "Make your next clever move."
                }
                val fallbackToKept = selected == null &&
                    game.role == Role.PASSIVE &&
                    state.placements.isNotEmpty() &&
                    state.placements.all { move ->
                        game.dice.first { it.color == move.die }.status == DieStatus.KEPT
                    }
                val instruction = when {
                    selected == DieColor.WHITE -> "Your white die is wild. Choose any highlighted space."
                    selected != null -> "Choose a highlighted space on your sheet."
                    fallbackToKept -> "Nothing on the platter fits. Choose one of the kept dice instead."
                    game.role == Role.PASSIVE -> "Pick a die from the silver platter, then mark your sheet."
                    else -> "Pick a die below, then mark a matching space."
                }
                prompt to instruction
            }

            Phase.EXTRA -> {
                val instruction = if (game.extras > 0) {
                    "Use an extra die, or finish your turn and pass to the next player."
                } else {
                    "Your choices are complete. Finish your turn to advance."
                }
                "Nicely played." to instruction
            }

            Phase.OVER -> "That was pretty clever." to "Every choice added up. Start a new paper game whenever you’re ready."
        }
    }

    private fun locationLabel(
        area: Area,
        cell: Int,
        greenCount: Int,
        orangeCount: Int,
        purpleCount: Int,
    ): String = when (area) {
        Area.YELLOW -> "row ${cell / 4 + 1}, column ${cell % 4 + 1}"
        Area.BLUE -> "sum ${cell + 2}"
        Area.GREEN -> "space ${greenCount + 1}"
        Area.ORANGE -> "space ${orangeCount + 1}"
        Area.PURPLE -> "space ${purpleCount + 1}"
    }
}
