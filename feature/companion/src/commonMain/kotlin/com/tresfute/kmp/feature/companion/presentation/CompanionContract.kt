package com.tresfute.kmp.feature.companion.presentation

import com.tresfute.kmp.core.engine.Action
import com.tresfute.kmp.core.engine.Area
import com.tresfute.kmp.core.engine.Die
import com.tresfute.kmp.core.engine.DieColor
import com.tresfute.kmp.core.engine.DieStatus
import com.tresfute.kmp.core.engine.GameEngine
import com.tresfute.kmp.core.engine.GameState
import com.tresfute.kmp.core.engine.MatchEngine
import com.tresfute.kmp.core.engine.MatchPlayer
import com.tresfute.kmp.core.engine.MatchStage
import com.tresfute.kmp.core.engine.MatchState
import com.tresfute.kmp.core.engine.PaperSession
import com.tresfute.kmp.core.engine.PlayerStanding
import com.tresfute.kmp.core.engine.Score
import com.tresfute.kmp.core.mvi.UiEffect
import com.tresfute.kmp.core.mvi.UiEvent
import com.tresfute.kmp.core.mvi.UiState

public enum class CompanionModal {
    NEW_GAME,
    HOW_TO_PLAY,
    BACKUP,
}

public enum class RollRequestKind {
    ROLL,
    REROLL,
}

/**
 * Immutable UI state for the three-player Paper Companion screen.
 */
public data class CompanionUiState(
    public val session: PaperSession,
    public val isLoaded: Boolean = false,
    public val viewedPlayerIndex: Int? = null,
    public val selectedDie: DieColor? = null,
    public val activeModal: CompanionModal? = null,
    public val setupNames: List<String> = listOf("Player 1", "Player 2", "Player 3"),
    public val rollRequest: RollRequestKind? = null,
    public val rollInputs: Map<DieColor, Int> = emptyMap(),
    public val notice: String? = null,
    public val backupJsonDraft: String = "",
) : UiState {

    public val match: MatchState
        get() = session.match

    public val effectiveViewIndex: Int
        get() = (viewedPlayerIndex ?: match.currentPlayer).coerceIn(0, match.players.lastIndex)

    public val viewedPlayer: MatchPlayer
        get() = match.players[effectiveViewIndex]

    public val viewedGame: GameState
        get() = viewedPlayer.game

    public val viewedScore: Score
        get() = GameEngine.getScore(viewedGame)

    public val currentPlayer: MatchPlayer
        get() = match.players[match.currentPlayer]

    public val isReviewingOtherPlayer: Boolean
        get() = match.stage != MatchStage.OVER && effectiveViewIndex != match.currentPlayer

    public val standings: List<PlayerStanding>
        get() = MatchEngine.getStandings(match)

    public val engineLegalActions: List<Action>
        get() = MatchEngine.getMatchLegalActions(match)

    public val legalActions: List<Action>
        get() = if (isReviewingOtherPlayer) emptyList() else engineLegalActions

    public val placements: List<Action.Place>
        get() = legalActions.filterIsInstance<Action.Place>()

    public val activeMoves: List<Action>
        get() = legalActions.filter { action ->
            action is Action.BonusMove || (action is Action.Place && action.die == selectedDie)
        }

    public val isBonusPending: Boolean
        get() = viewedGame.pending.isNotEmpty()

    public val canUndo: Boolean
        get() = session.canUndo

    public val availableDiceForRoll: List<Die>
        get() = currentPlayer.game.dice.filter { it.status == DieStatus.AVAILABLE }

    public val canConfirmRoll: Boolean
        get() = rollRequest != null &&
            availableDiceForRoll.isNotEmpty() &&
            availableDiceForRoll.all { die -> rollInputs[die.color] in 1..6 }

    public fun isDieSelectable(color: DieColor): Boolean =
        placements.any { it.die == color }

    public fun canPlaceIn(area: Area, cell: Int): Boolean =
        activeMoves.any { action ->
            (action is Action.Place && action.area == area && action.cell == cell) ||
                (action is Action.BonusMove && action.area == area && action.cell == cell)
        }

    public fun hasRollAction(): Boolean = Action.Roll in legalActions

    public fun hasRerollAction(): Boolean = Action.Reroll in legalActions

    public fun hasPassAction(): Boolean = Action.Pass in legalActions

    public fun hasFinishAction(): Boolean = Action.Finish in legalActions
}

/**
 * Discrete user and lifecycle events accepted by [PaperCompanionViewModel].
 */
public sealed interface CompanionEvent : UiEvent {
    public data object Initialize : CompanionEvent
    public data class UpdateSetupName(val index: Int, val name: String) : CompanionEvent
    public data object ConfirmNewGame : CompanionEvent
    public data class StartNewGame(val names: List<String>) : CompanionEvent
    public data class SelectViewedPlayer(val index: Int?) : CompanionEvent
    public data class ToggleDieSelection(val color: DieColor) : CompanionEvent
    public data class MarkSheetCell(val area: Area, val cell: Int) : CompanionEvent
    public data class RequestPhysicalRoll(val kind: RollRequestKind) : CompanionEvent
    public data class SetPhysicalDieValue(val color: DieColor, val value: Int) : CompanionEvent
    public data object ConfirmPhysicalRoll : CompanionEvent
    public data object DismissPhysicalRoll : CompanionEvent
    public data object PassTurn : CompanionEvent
    public data object FinishTurn : CompanionEvent
    public data object FocusExtraDie : CompanionEvent
    public data object UndoLastMove : CompanionEvent
    public data class RecordSuggestedAction(val action: Action) : CompanionEvent
    public data class OpenModal(val modal: CompanionModal) : CompanionEvent
    public data object DismissModal : CompanionEvent
    public data class UpdateBackupJsonDraft(val rawJson: String) : CompanionEvent
    public data class ImportBackupJson(val rawJson: String) : CompanionEvent
    public data object ExportBackupRequested : CompanionEvent
    public data object DismissNotice : CompanionEvent
}

/**
 * One-shot effects emitted by [PaperCompanionViewModel].
 */
public sealed interface CompanionEffect : UiEffect {
    public data class BackupExportReady(val json: String, val suggestedFileName: String) : CompanionEffect
    public data class ShowNotice(val message: String) : CompanionEffect
}
