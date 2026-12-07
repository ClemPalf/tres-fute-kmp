package com.tresfute.kmp.feature.companion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tresfute.kmp.core.engine.Action
import com.tresfute.kmp.core.engine.GameEngine
import com.tresfute.kmp.core.engine.MatchEngine
import com.tresfute.kmp.core.engine.MatchStage
import com.tresfute.kmp.core.engine.MatchState
import com.tresfute.kmp.core.solver.AdviceMode
import com.tresfute.kmp.core.solver.SolverAnalysis
import com.tresfute.kmp.feature.companion.presentation.ActionFormatter
import com.tresfute.kmp.feature.companion.presentation.AdvisorEvent
import com.tresfute.kmp.feature.companion.presentation.AdvisorUiState
import kotlin.math.roundToInt

@Composable
public fun AdvisorCard(
    match: MatchState,
    advisorState: AdvisorUiState,
    wideLayout: Boolean,
    onAdvisorEvent: (AdvisorEvent) -> Unit,
    onRecordSuggested: (Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    val result = advisorState.resultFor(match)
    val suggestedAction = result?.suggestedAction
    val standings = MatchEngine.getStandings(match)
    val currentPlayer = match.players[match.currentPlayer]
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(CompanionColors.AdvisorBgStart, CompanionColors.AdvisorBgEnd),
                ),
            )
            .border(1.dp, CompanionColors.Border, shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "YOUR TABLE COMPANION",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    color = CompanionColors.InkMuted,
                )
                Text(
                    text = if (match.stage == MatchStage.OVER) "The final picture." else "A second opinion, every turn.",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = CompanionColors.InkPrimary,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(CompanionColors.CardSurface)
                    .border(1.dp, CompanionColors.Border, RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "ON-DEVICE",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = CompanionColors.Pine,
                )
            }
        }

        if (wideLayout) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.Top,
            ) {
                MoveAdviceColumn(
                    match = match,
                    currentPlayerName = currentPlayer.name,
                    advisorState = advisorState,
                    result = result,
                    suggestedAction = suggestedAction,
                    standings = standings,
                    onAdvisorEvent = onAdvisorEvent,
                    onRecordSuggested = onRecordSuggested,
                    modifier = Modifier.weight(1f),
                )
                ForecastColumn(
                    match = match,
                    result = result,
                    standings = standings,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            MoveAdviceColumn(
                match = match,
                currentPlayerName = currentPlayer.name,
                advisorState = advisorState,
                result = result,
                suggestedAction = suggestedAction,
                standings = standings,
                onAdvisorEvent = onAdvisorEvent,
                onRecordSuggested = onRecordSuggested,
            )
            HorizontalDivider(color = CompanionColors.Border)
            ForecastColumn(
                match = match,
                result = result,
                standings = standings,
            )
        }
    }
}

@Composable
private fun MoveAdviceColumn(
    match: MatchState,
    currentPlayerName: String,
    advisorState: AdvisorUiState,
    result: SolverAnalysis?,
    suggestedAction: Action?,
    standings: List<com.tresfute.kmp.core.engine.PlayerStanding>,
    onAdvisorEvent: (AdvisorEvent) -> Unit,
    onRecordSuggested: (Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAlternatives by remember { mutableStateOf(false) }
    val winners = standings.filter { it.rank == 1 }
    val headline = when {
        match.stage == MatchStage.OVER -> {
            winners.joinToString(" & ") { it.name } +
                if (winners.size > 1) " share the win" else " wins"
        }

        suggestedAction != null -> ActionFormatter.describeAction(suggestedAction, match)
        advisorState.isBusy -> "Reading the table…"
        else -> "Ask the solver about this position"
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (match.stage == MatchStage.OVER) {
                "GAME COMPLETE"
            } else {
                "SUGGESTION FOR ${currentPlayerName.uppercase()}"
            },
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            color = CompanionColors.InkSecondary,
        )

        Text(
            text = headline,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = CompanionColors.InkPrimary,
            lineHeight = 23.sp,
        )

        if (suggestedAction != null) {
            val buttonLabel = if (suggestedAction == Action.Roll || suggestedAction == Action.Reroll) {
                "Enter physical roll →"
            } else {
                "Record this move →"
            }
            Button(
                onClick = { onRecordSuggested(suggestedAction) },
                colors = ButtonDefaults.buttonColors(containerColor = CompanionColors.PineDark),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(buttonLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        if (match.stage != MatchStage.OVER) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onAdvisorEvent(AdvisorEvent.RunAnalysis(AdviceMode.QUICK)) },
                    enabled = !advisorState.isBusy,
                    shape = RoundedCornerShape(7.dp),
                ) {
                    Text("Quick", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { onAdvisorEvent(AdvisorEvent.RunAnalysis(AdviceMode.BALANCED)) },
                    enabled = !advisorState.isBusy,
                    shape = RoundedCornerShape(7.dp),
                ) {
                    Text("Compare moves", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { onAdvisorEvent(AdvisorEvent.RunAnalysis(AdviceMode.DEEP)) },
                    enabled = !advisorState.isBusy,
                    shape = RoundedCornerShape(7.dp),
                ) {
                    Text("Deep search", fontSize = 11.sp)
                }
            }
        }

        if (advisorState.isBusy) {
            val progressText = buildString {
                append(advisorState.phaseLabel.ifEmpty { "Analyzing" })
                advisorState.progress?.let { p ->
                    if (p.total > 0) append(" · ${p.completed}/${p.total}")
                }
                append(" · ${advisorState.elapsedSeconds}s")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = CompanionColors.Pine,
                )
                Text(
                    text = progressText,
                    fontSize = 11.sp,
                    color = CompanionColors.InkSecondary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onAdvisorEvent(AdvisorEvent.CancelAnalysis) }) {
                    Text("Cancel", fontSize = 11.sp)
                }
            }
        }

        advisorState.errorMessage?.let { error ->
            Text(
                text = error,
                fontSize = 11.sp,
                color = CompanionColors.DangerInk,
            )
        }

        if (result != null && !advisorState.isBusy) {
            val modeName = when (result.mode) {
                AdviceMode.QUICK -> "Quick neural suggestion"
                AdviceMode.BALANCED -> "Move comparison"
                AdviceMode.DEEP -> "Deep search"
            }
            val elapsed = ((result.elapsedSeconds * 10).roundToInt() / 10.0)
            Text(
                text = if (result.complete) {
                    "Actual final scores."
                } else {
                    "$modeName · ${elapsed}s. Advice aims for the highest expected score."
                },
                fontSize = 10.sp,
                color = CompanionColors.InkMuted,
            )
        }

        if (result != null && result.alternatives.isNotEmpty()) {
            Text(
                text = if (showAlternatives) "Hide compared moves ▴" else "Compared moves (${result.alternatives.size}) ▾",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = CompanionColors.Pine,
                modifier = Modifier.clickable { showAlternatives = !showAlternatives },
            )
            if (showAlternatives) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    result.alternatives.take(5).forEach { estimate ->
                        val chosenMark = if (estimate.actionId == result.actionId) " ✓" else ""
                        val pts = ((estimate.estimatedFinalScore * 10).roundToInt() / 10.0)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = ActionFormatter.describeAction(estimate.action, match) + chosenMark,
                                fontSize = 11.sp,
                                color = CompanionColors.InkPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "$pts pts",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CompanionColors.Pine,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastColumn(
    match: MatchState,
    result: SolverAnalysis?,
    standings: List<com.tresfute.kmp.core.engine.PlayerStanding>,
    modifier: Modifier = Modifier,
) {
    val sortedProjections = result?.players
        ?.sortedWith(
            compareByDescending<com.tresfute.kmp.core.solver.PlayerProjection> { it.firstPlaceProbability }
                .thenByDescending { it.expectedScore },
        )
        .orEmpty()
    val topProb = sortedProjections.firstOrNull()?.firstPlaceProbability
    val projectedLeaders = sortedProjections
        .filter { it.firstPlaceProbability == topProb }
        .map { it.name }
    val paperWinners = standings.filter { it.rank == 1 }
    val paperLeaderLabel = paperWinners.joinToString(" & ") { it.name }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = if (match.stage == MatchStage.OVER) "FINAL STANDINGS" else "WHO IS LIKELY TO WIN?",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            color = CompanionColors.InkSecondary,
        )
        Text(
            text = when {
                match.stage == MatchStage.OVER -> "$paperLeaderLabel finished first."
                projectedLeaders.isNotEmpty() -> {
                    val verb = if (projectedLeaders.size > 1) "share" else "has"
                    "${projectedLeaders.joinToString(" & ")} $verb the highest simulated chance of first place."
                }

                else -> "Waiting for simulated finishes…"
            },
            fontSize = 12.sp,
            color = CompanionColors.Pine,
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            Text("PLAYER / NOW", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = CompanionColors.InkMuted, modifier = Modifier.weight(1f))
            Text(
                text = if (match.stage == MatchStage.OVER) "FINAL" else "PROJECTED",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = CompanionColors.InkMuted,
                modifier = Modifier.padding(end = 12.dp),
            )
            Text(
                text = if (match.stage == MatchStage.OVER) "RANK" else "1ST / TIED",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = CompanionColors.InkMuted,
            )
        }

        match.players.forEachIndexed { seat, player ->
            val proj = result?.players?.firstOrNull { it.seat == seat }
            val standing = standings.first { it.index == seat }
            val nowPoints = GameEngine.getScore(player.game).total

            HorizontalDivider(color = CompanionColors.BorderSubtle)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(CompanionColors.PlayerColors[seat % CompanionColors.PlayerColors.size]),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${seat + 1}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = player.name,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CompanionColors.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text("$nowPoints pts now", fontSize = 10.sp, color = CompanionColors.InkMuted)
                }
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 8.dp)) {
                    Text(
                        text = when {
                            match.stage == MatchStage.OVER -> standing.score.total.toString()
                            proj != null -> proj.expectedScore.roundToInt().toString()
                            else -> "—"
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = CompanionColors.InkPrimary,
                    )
                    if (proj != null && match.stage != MatchStage.OVER) {
                        Text(
                            text = "${proj.scoreLow.roundToInt()}–${proj.scoreHigh.roundToInt()}",
                            fontSize = 9.sp,
                            color = CompanionColors.InkMuted,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = when {
                            match.stage == MatchStage.OVER -> "#${standing.rank}"
                            proj != null -> "${(proj.firstPlaceProbability * 100).roundToInt()}%"
                            else -> "—"
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = CompanionColors.Pine,
                    )
                    if (proj != null && match.stage != MatchStage.OVER) {
                        Box(
                            modifier = Modifier
                                .size(width = 48.dp, height = 3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(CompanionColors.Border),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(proj.firstPlaceProbability.toFloat().coerceIn(0f, 1f))
                                    .height(3.dp)
                                    .background(CompanionColors.Sage),
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = if (match.stage == MatchStage.OVER) {
                "Ties use the highest single color score, then share the win."
            } else {
                val samples = result?.forecastSamples ?: 0
                "$samples simulated finishes · assumes all three players follow the trained policy."
            },
            fontSize = 10.sp,
            color = CompanionColors.InkMuted,
        )
    }
}
