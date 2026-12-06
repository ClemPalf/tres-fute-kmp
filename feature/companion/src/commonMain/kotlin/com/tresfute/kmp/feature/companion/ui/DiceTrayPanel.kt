package com.tresfute.kmp.feature.companion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tresfute.kmp.core.engine.Area
import com.tresfute.kmp.core.engine.DieColor
import com.tresfute.kmp.core.engine.DieStatus
import com.tresfute.kmp.core.engine.GameEngine
import com.tresfute.kmp.core.engine.MatchStage
import com.tresfute.kmp.core.engine.Phase
import com.tresfute.kmp.core.engine.Role
import com.tresfute.kmp.feature.companion.presentation.ActionFormatter
import com.tresfute.kmp.feature.companion.presentation.CompanionEvent
import com.tresfute.kmp.feature.companion.presentation.CompanionModal
import com.tresfute.kmp.feature.companion.presentation.CompanionUiState
import com.tresfute.kmp.feature.companion.presentation.RollRequestKind

@Composable
public fun CompanionTopBar(
    onNewGame: () -> Unit,
    onHelp: () -> Unit,
    onBackup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(CompanionColors.Surface)
            .border(1.dp, CompanionColors.Border)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = "très futé.",
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                color = CompanionColors.InkPrimary,
            )
            Text(
                text = "PAPER COMPANION · 3 PLAYERS",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
                color = CompanionColors.InkMuted,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = onNewGame,
                colors = ButtonDefaults.buttonColors(containerColor = CompanionColors.Pine),
                shape = RoundedCornerShape(9.dp),
            ) {
                Text("New game", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onHelp,
                shape = RoundedCornerShape(9.dp),
            ) {
                Text("Rules", fontSize = 12.sp, color = CompanionColors.InkPrimary)
            }
            OutlinedButton(
                onClick = onBackup,
                shape = RoundedCornerShape(9.dp),
            ) {
                Text("Save", fontSize = 12.sp, color = CompanionColors.InkPrimary)
            }
        }
    }
}

@Composable
public fun PlayerStripCard(
    state: CompanionUiState,
    onSelectPlayer: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val match = state.match
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            match.players.forEachIndexed { index, player ->
                val isViewed = state.effectiveViewIndex == index
                val isCurrent = match.stage != MatchStage.OVER && match.currentPlayer == index
                val statusText = when {
                    match.stage == MatchStage.OVER -> "Final score"
                    isCurrent && match.stage == MatchStage.ROUND_BONUS -> "Round bonus"
                    isCurrent -> "Playing now"
                    index == match.activePlayer -> "Active player"
                    else -> "Waiting"
                }
                val shape = RoundedCornerShape(14.dp)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(if (isViewed) CompanionColors.CardSurface else CompanionColors.Surface)
                        .border(
                            width = if (isCurrent) 2.dp else 1.dp,
                            color = if (isCurrent) CompanionColors.Pine else CompanionColors.Border,
                            shape = shape,
                        )
                        .clickable { onSelectPlayer(index) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(CompanionColors.PlayerColors[index % CompanionColors.PlayerColors.size]),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${index + 1}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = player.name,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = CompanionColors.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = statusText,
                            fontSize = 10.sp,
                            color = if (isCurrent) CompanionColors.Pine else CompanionColors.InkMuted,
                        )
                    }
                    Text(
                        text = "${GameEngine.getScore(player.game).total}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CompanionColors.InkPrimary,
                    )
                }
            }
        }

        val turnBanner = when (match.stage) {
            MatchStage.OVER -> "Game complete. Select any player to review their sheet."
            MatchStage.ROUND_BONUS -> "${state.currentPlayer.name} · Choose your round-four bonus"
            MatchStage.ACTIVE -> "${state.currentPlayer.name} · Active turn"
            MatchStage.PASSIVE -> "${state.currentPlayer.name} · Choose from ${match.players[match.activePlayer].name}’s platter"
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CompanionColors.SageTint.copy(alpha = 0.65f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(turnBanner, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CompanionColors.Pine)
            Text("ROUND ${match.round} / ${match.rounds}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CompanionColors.InkSecondary)
        }
    }
}

@Composable
public fun DiceTrayPanel(
    state: CompanionUiState,
    onEvent: (CompanionEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val game = state.viewedGame
    val (prompt, instruction) = ActionFormatter.describePromptAndInstruction(state)
    val availableCount = game.dice.count { it.status == DieStatus.AVAILABLE }
    val keptOrPlatter = if (game.role == Role.ACTIVE) {
        game.dice.filter { it.status == DieStatus.KEPT }
    } else {
        game.dice.filter { it.status == DieStatus.PLATTER }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(CompanionColors.CardSurface)
                .border(1.dp, CompanionColors.Border, RoundedCornerShape(18.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (state.isBonusPending) "BONUS UNLOCKED" else if (game.phase == Phase.OVER) "WELL PLAYED" else "THE DICE TRAY",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    color = CompanionColors.InkMuted,
                )
                Text(
                    text = if (game.role == Role.ACTIVE) {
                        "ROLL ${minOf(game.rolls + if (game.phase == Phase.ROLL) 1 else 0, 3)} OF 3"
                    } else {
                        "SILVER PLATTER"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = CompanionColors.Pine,
                )
            }

            Text(prompt, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CompanionColors.InkPrimary)
            Text(instruction, fontSize = 12.sp, color = CompanionColors.InkSecondary, lineHeight = 18.sp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                for (die in game.dice) {
                    val selectable = state.isDieSelectable(die.color) && !state.isBonusPending
                    val selected = state.selectedDie == die.color
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (selected) 2.5.dp else 0.dp,
                                    color = if (selected) CompanionColors.Pine else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .padding(2.dp)
                                .alpha(if (selectable || game.phase == Phase.ROLL) 1f else 0.4f)
                                .clickable(enabled = selectable) {
                                    onEvent(CompanionEvent.ToggleDieSelection(die.color))
                                },
                        ) {
                            DieFace(value = die.value, color = die.color, size = 42.dp)
                        }
                        Text(
                            text = if (die.color == DieColor.WHITE) "Wild" else die.color.displayName.take(3),
                            fontSize = 10.sp,
                            color = CompanionColors.InkSecondary,
                        )
                        if (game.role == Role.ACTIVE && die.status != DieStatus.AVAILABLE) {
                            Text(
                                text = die.status.wireName,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = CompanionColors.InkMuted,
                            )
                        }
                    }
                }
            }

            when {
                state.isReviewingOtherPlayer -> {
                    PrimaryActionButton("Back to ${state.currentPlayer.name}’s turn") {
                        onEvent(CompanionEvent.SelectViewedPlayer(null))
                    }
                }

                state.isBonusPending -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CompanionColors.SageTint)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Choose your free mark on the highlighted sheet space.",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CompanionColors.Pine,
                        )
                    }
                }

                state.hasRollAction() -> {
                    val label = if (game.rolls > 0) {
                        val noun = if (availableCount == 1) "die" else "dice"
                        "Enter $availableCount remaining $noun"
                    } else {
                        "Enter physical dice"
                    }
                    PrimaryActionButton(label) {
                        onEvent(CompanionEvent.RequestPhysicalRoll(RollRequestKind.ROLL))
                    }
                }

                state.hasFinishAction() -> {
                    PrimaryActionButton("Finish turn") {
                        onEvent(CompanionEvent.FinishTurn)
                    }
                }

                game.phase == Phase.OVER -> {
                    PrimaryActionButton("Start new paper game") {
                        onEvent(CompanionEvent.OpenModal(CompanionModal.NEW_GAME))
                    }
                }

                state.hasPassAction() -> {
                    PrimaryActionButton("No moves · skip selection") {
                        onEvent(CompanionEvent.PassTurn)
                    }
                }

                else -> {
                    Text(
                        text = if (state.selectedDie != null) {
                            "Tap a highlighted space on the score sheet."
                        } else {
                            "Select a die above to highlight legal spaces."
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = CompanionColors.Pine,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { onEvent(CompanionEvent.RequestPhysicalRoll(RollRequestKind.REROLL)) },
                    enabled = state.hasRerollAction(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("↻ Reroll (${game.rerolls})", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { onEvent(CompanionEvent.FocusExtraDie) },
                    enabled = game.phase == Phase.EXTRA && !state.isBonusPending && game.extras > 0 && state.placements.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("+1 Extra (${game.extras})", fontSize = 12.sp)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(CompanionColors.Background)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (game.role == Role.ACTIVE) "DICE KEPT" else "ON THE PLATTER",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CompanionColors.InkMuted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    keptOrPlatter.forEach { die ->
                        DieFace(value = die.value, color = die.color, size = 24.dp)
                    }
                }
            }
        }

        // Fox summary card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CompanionColors.CardSurface)
                .border(1.dp, CompanionColors.Border, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FoxIcon(size = 28.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Foxes (${game.foxes})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = CompanionColors.InkPrimary,
                )
                Text(
                    text = "${game.foxes} × ${state.viewedScore.lowestColorScore} lowest = ${state.viewedScore.foxes} pts",
                    fontSize = 11.sp,
                    color = CompanionColors.InkSecondary,
                )
            }
            Text(
                text = "${state.viewedScore.total} pts",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = CompanionColors.Pine,
            )
        }

        // Last move + Undo
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CompanionColors.CardSurface)
                .border(1.dp, CompanionColors.Border, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("LAST MOVE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CompanionColors.InkMuted)
                TextButton(
                    onClick = { onEvent(CompanionEvent.UndoLastMove) },
                    enabled = state.canUndo,
                ) {
                    Text("Undo", fontSize = 12.sp)
                }
            }
            Text(
                text = game.log.lastOrNull().orEmpty(),
                fontSize = 12.sp,
                color = CompanionColors.InkSecondary,
            )
        }
    }
}

@Composable
public fun ScoreBreakdownStrip(
    state: CompanionUiState,
    modifier: Modifier = Modifier,
) {
    val score = state.viewedScore
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CompanionColors.CardSurface)
            .border(1.dp, CompanionColors.Border, RoundedCornerShape(14.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (area in Area.entries) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(area.displayName.take(3).uppercase(), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = CompanionColors.areaInk(area))
                Text("${score.pointsFor(area)}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CompanionColors.InkPrimary)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("FOX", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = CompanionColors.OrangeInk)
            Text("${score.foxes}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CompanionColors.InkPrimary)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("TOTAL", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = CompanionColors.Pine)
            Text("${score.total} pts", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = CompanionColors.Pine)
        }
    }
}

@Composable
public fun FinalLeaderboardCard(
    state: CompanionUiState,
    onSelectPlayer: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val standings = state.standings
    val winners = standings.filter { it.rank == 1 }
    val headline = winners.joinToString(" & ") { it.name } +
        if (winners.size > 1) " share the win!" else " wins!"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CompanionColors.CardSurface)
            .border(1.5.dp, CompanionColors.Pine, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(headline, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = CompanionColors.Pine)
        standings.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (row.rank == 1) CompanionColors.SageTint.copy(alpha = 0.6f) else CompanionColors.Background)
                    .clickable { onSelectPlayer(row.index) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("#${row.rank}  ${row.name}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CompanionColors.InkPrimary)
                Text(
                    text = "Y ${row.score.yellow} · B ${row.score.blue} · G ${row.score.green} · O ${row.score.orange} · P ${row.score.purple} · F ${row.score.foxes}",
                    fontSize = 10.sp,
                    color = CompanionColors.InkSecondary,
                )
                Text("${row.score.total} pts", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = CompanionColors.Pine)
            }
        }
        Text(
            text = "Ties go to the highest single color score. Exact ties share the win.",
            fontSize = 11.sp,
            color = CompanionColors.InkMuted,
        )
    }
}

@Composable
private fun PrimaryActionButton(
    label: String,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(44.dp),
        colors = ButtonDefaults.buttonColors(containerColor = CompanionColors.PineDark),
        shape = RoundedCornerShape(10.dp),
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
