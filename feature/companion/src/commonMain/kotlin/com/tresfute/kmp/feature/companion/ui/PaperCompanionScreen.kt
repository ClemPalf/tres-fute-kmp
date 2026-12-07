package com.tresfute.kmp.feature.companion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tresfute.kmp.core.engine.MatchStage
import com.tresfute.kmp.feature.companion.presentation.AdvisorEvent
import com.tresfute.kmp.feature.companion.presentation.AdvisorViewModel
import com.tresfute.kmp.feature.companion.presentation.CompanionEvent
import com.tresfute.kmp.feature.companion.presentation.CompanionModal
import com.tresfute.kmp.feature.companion.presentation.PaperCompanionViewModel

@Composable
public fun PaperCompanionScreen(
    companionViewModel: PaperCompanionViewModel,
    advisorViewModel: AdvisorViewModel,
    modifier: Modifier = Modifier,
) {
    val state by companionViewModel.state.collectAsStateWithLifecycle()
    val advisorState by advisorViewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        companionViewModel.dispatch(CompanionEvent.Initialize)
    }
    LaunchedEffect(state.match) {
        advisorViewModel.dispatch(AdvisorEvent.MatchChanged(state.match))
    }

    val suggestedAction = advisorState.suggestedActionFor(state.match)

    CompanionTheme {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(CompanionColors.Background)
                .safeDrawingPadding(),
        ) {
            CompanionTopBar(
                onNewGame = { companionViewModel.dispatch(CompanionEvent.OpenModal(CompanionModal.NEW_GAME)) },
                onHelp = { companionViewModel.dispatch(CompanionEvent.OpenModal(CompanionModal.HOW_TO_PLAY)) },
                onBackup = { companionViewModel.dispatch(CompanionEvent.OpenModal(CompanionModal.BACKUP)) },
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter,
            ) {
                val wideLayout = maxWidth >= 900.dp

                Column(
                    modifier = Modifier
                        .widthIn(max = 1160.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    state.notice?.let { message ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(CompanionColors.SageTint)
                                .border(1.dp, CompanionColors.Pine.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(message, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = CompanionColors.Pine)
                            TextButton(onClick = { companionViewModel.dispatch(CompanionEvent.DismissNotice) }) {
                                Text("Dismiss", fontSize = 11.sp)
                            }
                        }
                    }

                    AdvisorCard(
                        match = state.match,
                        advisorState = advisorState,
                        wideLayout = wideLayout,
                        onAdvisorEvent = advisorViewModel::dispatch,
                        onRecordSuggested = { action ->
                            companionViewModel.dispatch(CompanionEvent.RecordSuggestedAction(action))
                        },
                    )

                    PlayerStripCard(
                        state = state,
                        onSelectPlayer = { index ->
                            companionViewModel.dispatch(CompanionEvent.SelectViewedPlayer(index))
                        },
                    )

                    if (wideLayout) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            ScoreSheetCard(
                                state = state,
                                suggestedAction = suggestedAction,
                                onMarkCell = { area, cell ->
                                    companionViewModel.dispatch(CompanionEvent.MarkSheetCell(area, cell))
                                },
                                modifier = Modifier.weight(1.45f),
                            )
                            DiceTrayPanel(
                                state = state,
                                onEvent = companionViewModel::dispatch,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        DiceTrayPanel(
                            state = state,
                            onEvent = companionViewModel::dispatch,
                        )
                        ScoreSheetCard(
                            state = state,
                            suggestedAction = suggestedAction,
                            onMarkCell = { area, cell ->
                                companionViewModel.dispatch(CompanionEvent.MarkSheetCell(area, cell))
                            },
                        )
                    }

                    ScoreBreakdownStrip(state = state)

                    if (state.match.stage == MatchStage.OVER) {
                        FinalLeaderboardCard(
                            state = state,
                            onSelectPlayer = { index ->
                                companionViewModel.dispatch(CompanionEvent.SelectViewedPlayer(index))
                            },
                        )
                    }

                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Très Futé / Ganz schön clever · Unofficial KMP Paper Companion",
                            fontSize = 11.sp,
                            color = CompanionColors.InkMuted,
                        )
                    }
                }
            }
        }

        CompanionDialogs(
            state = state,
            onEvent = companionViewModel::dispatch,
        )
    }
}
