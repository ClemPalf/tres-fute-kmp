package com.tresfute.kmp.feature.companion.presentation

import com.tresfute.kmp.core.engine.Action
import com.tresfute.kmp.core.engine.Area
import com.tresfute.kmp.core.engine.DieColor
import com.tresfute.kmp.core.engine.GameEngine
import com.tresfute.kmp.core.engine.MatchState
import com.tresfute.kmp.core.engine.PaperSessionEngine
import com.tresfute.kmp.core.solver.AdviceMode
import com.tresfute.kmp.core.solver.MatchAdvisor
import com.tresfute.kmp.core.solver.PlayerProjection
import com.tresfute.kmp.core.solver.SolverAnalysis
import com.tresfute.kmp.core.solver.SolverProgress
import com.tresfute.kmp.core.storage.DefaultPaperSessionRepository
import com.tresfute.kmp.core.storage.InMemorySessionStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CompanionViewModelsTest {

    private val testDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun companionViewModelRecordsPhysicalRollMarksCellPersistsAndUndoes() = runTest {
        val storage = InMemorySessionStorage()
        val repository = DefaultPaperSessionRepository(storage)
        val viewModel = PaperCompanionViewModel(repository = repository, seedProvider = { 42L })

        viewModel.dispatch(CompanionEvent.Initialize)
        advanceUntilIdle()
        assertEquals(CompanionModal.NEW_GAME, viewModel.currentState.activeModal)

        viewModel.dispatch(CompanionEvent.StartNewGame(listOf("Alice", "Bob", "Charlie")))
        advanceUntilIdle()
        assertNull(viewModel.currentState.activeModal)
        assertEquals(listOf("Alice", "Bob", "Charlie"), viewModel.currentState.match.players.map { it.name })

        viewModel.dispatch(CompanionEvent.RequestPhysicalRoll(RollRequestKind.ROLL))
        assertEquals(RollRequestKind.ROLL, viewModel.currentState.rollRequest)
        val physical = mapOf(
            DieColor.YELLOW to 3,
            DieColor.BLUE to 2,
            DieColor.GREEN to 4,
            DieColor.ORANGE to 5,
            DieColor.PURPLE to 6,
            DieColor.WHITE to 1,
        )
        physical.forEach { (color, value) ->
            viewModel.dispatch(CompanionEvent.SetPhysicalDieValue(color, value))
        }
        assertTrue(viewModel.currentState.canConfirmRoll)
        viewModel.dispatch(CompanionEvent.ConfirmPhysicalRoll)
        advanceUntilIdle()

        assertNull(viewModel.currentState.rollRequest)
        assertEquals(listOf(3, 2, 4, 5, 6, 1), viewModel.currentState.viewedGame.dice.map { it.value })

        viewModel.dispatch(CompanionEvent.ToggleDieSelection(DieColor.YELLOW))
        assertEquals(DieColor.YELLOW, viewModel.currentState.selectedDie)
        viewModel.dispatch(CompanionEvent.MarkSheetCell(Area.YELLOW, 0))
        advanceUntilIdle()

        assertTrue(viewModel.currentState.viewedGame.sheet.yellow[0])
        assertTrue(viewModel.currentState.canUndo)
        assertEquals(viewModel.currentState.session, repository.loadOrNull())

        viewModel.dispatch(CompanionEvent.UndoLastMove)
        advanceUntilIdle()
        assertFalse(viewModel.currentState.viewedGame.sheet.yellow[0])
    }

    @Test
    fun advisorViewModelDebouncesAutoQuickAnalysisAndCancelsCleanly() = runTest {
        var calls = 0
        val fakeAdvisor = object : MatchAdvisor {
            override suspend fun analyze(
                match: MatchState,
                mode: AdviceMode,
                planningKey: Long,
                onProgress: (SolverProgress) -> Unit,
                onPartialResult: (SolverAnalysis) -> Unit,
            ): SolverAnalysis {
                calls++
                onProgress(SolverProgress("Simulating", 1, 2))
                delay(500L)
                return SolverAnalysis(
                    actionId = GameEngine.ROLL_ACTION_ID,
                    policyActionId = GameEngine.ROLL_ACTION_ID,
                    playerSeat = match.currentPlayer,
                    complete = false,
                    mode = mode,
                    forecastSamples = mode.forecastSamples,
                    elapsedSeconds = 0.5,
                    players = match.players.mapIndexed { idx, player ->
                        PlayerProjection(
                            seat = idx,
                            name = player.name,
                            currentScore = 0,
                            expectedScore = 240.0 + idx,
                            scoreLow = 200.0,
                            scoreHigh = 280.0,
                            firstPlaceProbability = 0.33,
                            samples = mode.forecastSamples,
                        )
                    },
                    alternatives = emptyList(),
                )
            }
        }

        val advisorVm = AdvisorViewModel(
            advisorLoader = { fakeAdvisor },
            computationDispatcher = testDispatcher,
            autoDebounceMs = 700L,
            planningKeyProvider = { 123L },
        )

        val session = PaperSessionEngine.createSession(listOf("Alice", "Bob", "Charlie"), 1L)
        advisorVm.dispatch(AdvisorEvent.MatchChanged(session.match))

        advanceTimeBy(300L)
        assertEquals(0, calls)

        advanceUntilIdle()
        assertEquals(1, calls)
        assertFalse(advisorVm.currentState.isBusy)
        assertEquals(Action.Roll, advisorVm.currentState.suggestedActionFor(session.match))
        assertNotNull(advisorVm.currentState.resultFor(session.match))

        advisorVm.dispatch(AdvisorEvent.RunAnalysis(AdviceMode.BALANCED))
        advanceTimeBy(100L)
        assertTrue(advisorVm.currentState.isBusy)
        advisorVm.dispatch(AdvisorEvent.CancelAnalysis)
        advanceUntilIdle()
        assertFalse(advisorVm.currentState.isBusy)
    }
}
