package com.tresfute.kmp.feature.companion.presentation

import com.tresfute.kmp.core.engine.Action
import com.tresfute.kmp.core.engine.DieColor
import com.tresfute.kmp.core.engine.PaperSession
import com.tresfute.kmp.core.engine.PaperSessionEngine
import com.tresfute.kmp.core.mvi.BlocObserver
import com.tresfute.kmp.core.mvi.BlocViewModel
import com.tresfute.kmp.core.mvi.NoOpBlocObserver
import com.tresfute.kmp.core.storage.PaperSessionRepository
import kotlin.random.Random

/**
 * Bloc-style ViewModel owning the three-player paper game session, physical dice recording,
 * undo history, sheet navigation, and local persistence.
 */
public class PaperCompanionViewModel(
    private val repository: PaperSessionRepository,
    private val seedProvider: () -> Long = { Random.nextLong(1L, 0xffffffffL) },
    observer: BlocObserver = NoOpBlocObserver,
) : BlocViewModel<CompanionUiState, CompanionEvent, CompanionEffect>(
    initialState = CompanionUiState(
        session = PaperSessionEngine.createSession(DEFAULT_PLAYER_NAMES, seed = 1L),
        setupNames = DEFAULT_PLAYER_NAMES,
    ),
    observer = observer,
) {

    override fun onEvent(event: CompanionEvent) {
        when (event) {
            CompanionEvent.Initialize -> handleInitialize(event)
            is CompanionEvent.UpdateSetupName -> handleUpdateSetupName(event)
            CompanionEvent.ConfirmNewGame -> startNewGame(currentState.setupNames, event)
            is CompanionEvent.StartNewGame -> startNewGame(event.names, event)
            is CompanionEvent.SelectViewedPlayer -> emit {
                copy(viewedPlayerIndex = event.index, selectedDie = null)
            }

            is CompanionEvent.ToggleDieSelection -> handleToggleDie(event.color)
            is CompanionEvent.MarkSheetCell -> handleMarkCell(event)
            is CompanionEvent.RequestPhysicalRoll -> handleRequestRoll(event.kind)
            is CompanionEvent.SetPhysicalDieValue -> emit {
                if (event.value in 1..6) {
                    copy(rollInputs = rollInputs + (event.color to event.value))
                } else {
                    this
                }
            }

            CompanionEvent.ConfirmPhysicalRoll -> handleConfirmRoll(event)
            CompanionEvent.DismissPhysicalRoll -> emit { copy(rollRequest = null, rollInputs = emptyMap()) }
            CompanionEvent.PassTurn -> commitAction(Action.Pass, event = event)
            CompanionEvent.FinishTurn -> commitAction(Action.Finish, event = event)
            CompanionEvent.FocusExtraDie -> {
                val firstDie = currentState.placements.firstOrNull()?.die ?: return
                emit { copy(selectedDie = firstDie) }
            }

            CompanionEvent.UndoLastMove -> handleUndo(event)
            is CompanionEvent.RecordSuggestedAction -> handleSuggestedAction(event)
            is CompanionEvent.OpenModal -> handleOpenModal(event.modal)
            CompanionEvent.DismissModal -> emit { copy(activeModal = null) }
            is CompanionEvent.UpdateBackupJsonDraft -> emit { copy(backupJsonDraft = event.rawJson) }
            is CompanionEvent.ImportBackupJson -> handleImportBackup(event)
            CompanionEvent.ExportBackupRequested -> handleExportBackup()
            CompanionEvent.DismissNotice -> emit { copy(notice = null) }
        }
    }

    override fun onEventError(event: CompanionEvent, error: Throwable) {
        val message = error.message ?: "Check the recorded move."
        emit { copy(notice = message) }
        emitEffect(CompanionEffect.ShowNotice(message))
    }

    private fun handleInitialize(event: CompanionEvent) {
        if (currentState.isLoaded) return
        launchEvent(event) {
            val saved = repository.loadOrNull()
            if (saved != null) {
                emit {
                    copy(
                        session = saved,
                        isLoaded = true,
                        setupNames = saved.match.players.map { it.name },
                        activeModal = null,
                    )
                }
            } else {
                val fresh = PaperSessionEngine.createSession(DEFAULT_PLAYER_NAMES, seedProvider())
                emit {
                    copy(
                        session = fresh,
                        isLoaded = true,
                        setupNames = DEFAULT_PLAYER_NAMES,
                        activeModal = CompanionModal.NEW_GAME,
                    )
                }
            }
        }
    }

    private fun handleUpdateSetupName(event: CompanionEvent.UpdateSetupName) {
        if (event.index !in 0..2) return
        val sanitized = event.name.take(24)
        emit {
            val updated = setupNames.toMutableList()
            updated[event.index] = sanitized
            copy(setupNames = updated)
        }
    }

    private fun startNewGame(rawNames: List<String>, event: CompanionEvent) {
        val normalized = (0 until 3).map { index ->
            rawNames.getOrNull(index)?.trim()?.ifEmpty { "Player ${index + 1}" } ?: "Player ${index + 1}"
        }
        val next = PaperSessionEngine.createSession(normalized, seedProvider())
        emit {
            copy(
                session = next,
                isLoaded = true,
                viewedPlayerIndex = null,
                selectedDie = null,
                activeModal = null,
                setupNames = normalized,
                rollRequest = null,
                rollInputs = emptyMap(),
                notice = null,
            )
        }
        persistSession(next, event)
    }

    private fun handleToggleDie(color: DieColor) {
        if (currentState.isBonusPending || !currentState.isDieSelectable(color)) return
        emit { copy(selectedDie = if (selectedDie == color) null else color) }
    }

    private fun handleMarkCell(event: CompanionEvent.MarkSheetCell) {
        if (currentState.isReviewingOtherPlayer) return
        val matchAction = currentState.activeMoves.firstOrNull { action ->
            (action is Action.Place && action.area == event.area && action.cell == event.cell) ||
                (action is Action.BonusMove && action.area == event.area && action.cell == event.cell)
        } ?: return
        commitAction(matchAction, event = event)
    }

    private fun handleRequestRoll(kind: RollRequestKind) {
        if (currentState.isReviewingOtherPlayer) return
        val requiredAction = if (kind == RollRequestKind.ROLL) Action.Roll else Action.Reroll
        if (requiredAction !in currentState.legalActions) return
        emit {
            copy(
                rollRequest = kind,
                rollInputs = emptyMap(),
                selectedDie = null,
            )
        }
    }

    private fun handleConfirmRoll(event: CompanionEvent) {
        val kind = currentState.rollRequest ?: return
        val action = if (kind == RollRequestKind.ROLL) Action.Roll else Action.Reroll
        commitAction(action, dice = currentState.rollInputs, event = event)
    }

    private fun handleSuggestedAction(event: CompanionEvent.RecordSuggestedAction) {
        emit { copy(viewedPlayerIndex = null, selectedDie = null) }
        when (event.action) {
            Action.Roll -> emit { copy(rollRequest = RollRequestKind.ROLL, rollInputs = emptyMap()) }
            Action.Reroll -> emit { copy(rollRequest = RollRequestKind.REROLL, rollInputs = emptyMap()) }
            else -> commitAction(event.action, event = event)
        }
    }

    private fun handleUndo(event: CompanionEvent) {
        if (!currentState.canUndo) return
        val previous = PaperSessionEngine.undoPaperAction(currentState.session)
        emit {
            copy(
                session = previous,
                viewedPlayerIndex = null,
                selectedDie = null,
                rollRequest = null,
                rollInputs = emptyMap(),
            )
        }
        persistSession(previous, event)
    }

    private fun handleOpenModal(modal: CompanionModal) {
        emit {
            copy(
                activeModal = modal,
                setupNames = if (modal == CompanionModal.NEW_GAME) {
                    session.match.players.map { it.name }
                } else {
                    setupNames
                },
                backupJsonDraft = if (modal == CompanionModal.BACKUP) {
                    repository.exportBackupJson(session)
                } else {
                    backupJsonDraft
                },
            )
        }
    }

    private fun handleImportBackup(event: CompanionEvent.ImportBackupJson) {
        val restored = repository.importBackupJson(event.rawJson)
        emit {
            copy(
                session = restored,
                isLoaded = true,
                viewedPlayerIndex = null,
                selectedDie = null,
                activeModal = null,
                setupNames = restored.match.players.map { it.name },
                rollRequest = null,
                rollInputs = emptyMap(),
                notice = "Paper game restored.",
            )
        }
        emitEffect(CompanionEffect.ShowNotice("Paper game restored."))
        persistSession(restored, event)
    }

    private fun handleExportBackup() {
        val json = repository.exportBackupJson(currentState.session)
        emit { copy(backupJsonDraft = json, notice = "Backup JSON prepared.") }
        emitEffect(
            CompanionEffect.BackupExportReady(
                json = json,
                suggestedFileName = "tres-fute-paper-${currentState.match.seed}.json",
            ),
        )
    }

    private fun commitAction(
        action: Action,
        dice: Map<DieColor, Int>? = null,
        event: CompanionEvent,
    ) {
        if (currentState.isReviewingOtherPlayer) return
        val next = PaperSessionEngine.applyPaperAction(currentState.session, action, dice)
        emit {
            copy(
                session = next,
                viewedPlayerIndex = null,
                selectedDie = null,
                rollRequest = null,
                rollInputs = emptyMap(),
                notice = null,
            )
        }
        persistSession(next, event)
    }

    private fun persistSession(session: PaperSession, event: CompanionEvent) {
        launchEvent(event) {
            repository.save(session)
        }
    }

    public companion object {
        public val DEFAULT_PLAYER_NAMES: List<String> = listOf("Player 1", "Player 2", "Player 3")
    }
}
