package com.tresfute.kmp.feature.companion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tresfute.kmp.core.engine.Action
import com.tresfute.kmp.core.engine.Area
import com.tresfute.kmp.core.engine.SheetRules
import com.tresfute.kmp.feature.companion.presentation.CompanionUiState

@Composable
public fun ScoreSheetCard(
    state: CompanionUiState,
    suggestedAction: Action?,
    onMarkCell: (Area, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CompanionColors.CardSurface)
            .border(1.dp, CompanionColors.Border, RoundedCornerShape(18.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${state.viewedPlayer.name}’s score sheet",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = CompanionColors.InkPrimary,
            )
            Text(
                text = "ORIGINAL · 01",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.5.sp,
                color = CompanionColors.InkMuted,
            )
        }

        YellowAreaSection(state, suggestedAction, onMarkCell)
        BlueAreaSection(state, suggestedAction, onMarkCell)
        TrackAreaSection(Area.GREEN, state, suggestedAction, onMarkCell)
        TrackAreaSection(Area.ORANGE, state, suggestedAction, onMarkCell)
        TrackAreaSection(Area.PURPLE, state, suggestedAction, onMarkCell)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(CompanionColors.SageTint)
                        .border(1.5.dp, CompanionColors.Pine, RoundedCornerShape(3.dp)),
                )
                Text("Available space", fontSize = 11.sp, color = CompanionColors.InkMuted)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                FoxIcon(size = 13.dp)
                Text("Fox = lowest color score", fontSize = 11.sp, color = CompanionColors.InkMuted)
            }
        }
    }
}

@Composable
private fun AreaHeading(
    area: Area,
    number: String,
    subtitle: String,
    points: Int,
) {
    val bg = CompanionColors.areaBackground(area)
    val ink = CompanionColors.areaInk(area)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(bg)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
                Text(number, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ink)
            }
            Column {
                Text(
                    text = area.displayName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = CompanionColors.InkPrimary,
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = CompanionColors.InkMuted,
                )
            }
        }
        Text(
            text = "$points pts",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = ink,
        )
    }
}

@Composable
private fun YellowAreaSection(
    state: CompanionUiState,
    suggestedAction: Action?,
    onMarkCell: (Area, Int) -> Unit,
) {
    val game = state.viewedGame
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CompanionColors.YellowBg.copy(alpha = 0.55f))
            .border(1.dp, CompanionColors.YellowInk.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AreaHeading(Area.YELLOW, "01", "Complete columns to score", state.viewedScore.yellow)
        for (row in 0 until 4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (col in 0 until 4) {
                    val cell = row * 4 + col
                    val printed = SheetRules.YELLOW[cell]
                    val filled = game.sheet.yellow[cell]
                    val legal = state.canPlaceIn(Area.YELLOW, cell)
                    val suggested = isSuggested(suggestedAction, Area.YELLOW, cell, state.isReviewingOtherPlayer)
                    SheetCellButton(
                        label = if (filled) "✕" else printed.toString(),
                        filled = filled,
                        preprinted = printed == null,
                        legal = legal,
                        suggested = suggested,
                        area = Area.YELLOW,
                        onClick = { onMarkCell(Area.YELLOW, cell) },
                        modifier = Modifier.weight(1f),
                    )
                }
                RewardBadge(
                    reward = SheetRules.YELLOW_REWARDS[row],
                    earned = "yellow-row-$row" in game.claimed,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SheetRules.YELLOW_POINTS.forEachIndexed { col, points ->
                val scored = (0 until 4).all { row -> game.sheet.yellow[row * 4 + col] }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = points.toString(),
                        fontSize = 11.sp,
                        fontWeight = if (scored) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (scored) CompanionColors.YellowInk else CompanionColors.InkMuted,
                    )
                }
            }
            RewardBadge(
                reward = com.tresfute.kmp.core.engine.Reward.Extra,
                earned = "yellow-diagonal" in game.claimed,
            )
        }
    }
}

@Composable
private fun BlueAreaSection(
    state: CompanionUiState,
    suggestedAction: Action?,
    onMarkCell: (Area, Int) -> Unit,
) {
    val game = state.viewedGame
    val markedCount = game.sheet.blue.count { it }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CompanionColors.BlueBg.copy(alpha = 0.55f))
            .border(1.dp, CompanionColors.BlueInk.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AreaHeading(Area.BLUE, "02", "Blue + white, always", state.viewedScore.blue)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SheetRules.BLUE_POINTS.drop(1).forEachIndexed { index, points ->
                val reached = markedCount >= index + 1
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (reached) CompanionColors.BlueInk else Color.White.copy(alpha = 0.7f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = points.toString(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (reached) Color.White else CompanionColors.InkMuted,
                    )
                }
            }
        }

        val gridRows = listOf(
            listOf(null, 0, 1, 2),
            listOf(3, 4, 5, 6),
            listOf(7, 8, 9, 10),
        )
        gridRows.forEachIndexed { rowIndex, cells ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (cell in cells) {
                    if (cell == null) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "B+W",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CompanionColors.BlueInk,
                            )
                        }
                    } else {
                        val filled = game.sheet.blue[cell]
                        val legal = state.canPlaceIn(Area.BLUE, cell)
                        val suggested = isSuggested(suggestedAction, Area.BLUE, cell, state.isReviewingOtherPlayer)
                        SheetCellButton(
                            label = if (filled) "✕" else (cell + 2).toString(),
                            filled = filled,
                            preprinted = false,
                            legal = legal,
                            suggested = suggested,
                            area = Area.BLUE,
                            onClick = { onMarkCell(Area.BLUE, cell) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                RewardBadge(
                    reward = SheetRules.BLUE_ROW_REWARDS[rowIndex],
                    earned = "blue-row-$rowIndex" in game.claimed,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SheetRules.BLUE_COL_REWARDS.forEachIndexed { col, reward ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    RewardBadge(
                        reward = reward,
                        earned = "blue-col-$col" in game.claimed,
                    )
                }
            }
            Spacer(modifier = Modifier.width(24.dp))
        }
    }
}

@Composable
private fun TrackAreaSection(
    area: Area,
    state: CompanionUiState,
    suggestedAction: Action?,
    onMarkCell: (Area, Int) -> Unit,
) {
    val game = state.viewedGame
    val length = when (area) {
        Area.GREEN -> game.sheet.green
        Area.ORANGE -> game.sheet.orange.size
        Area.PURPLE -> game.sheet.purple.size
        else -> 0
    }
    val rewards = when (area) {
        Area.GREEN -> SheetRules.GREEN_REWARDS
        Area.ORANGE -> SheetRules.ORANGE_REWARDS
        Area.PURPLE -> SheetRules.PURPLE_REWARDS
        else -> emptyMap()
    }
    val subtitle = when (area) {
        Area.GREEN -> "Meet the minimum"
        Area.ORANGE -> "Add every value"
        Area.PURPLE -> "Always go higher. Reset after 6."
        else -> ""
    }
    val number = when (area) {
        Area.GREEN -> "03"
        Area.ORANGE -> "04"
        Area.PURPLE -> "05"
        else -> ""
    }
    val areaBg = CompanionColors.areaBackground(area)
    val areaInk = CompanionColors.areaInk(area)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(areaBg.copy(alpha = 0.55f))
            .border(1.dp, areaInk.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AreaHeading(area, number, subtitle, state.viewedScore.pointsFor(area))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top,
        ) {
            for (index in 0 until 11) {
                val filled = index < length
                val isNext = index == length
                val legal = isNext && state.canPlaceIn(area, 0)
                val suggested = isNext && isSuggested(suggestedAction, area, 0, state.isReviewingOtherPlayer)
                val label = when {
                    area == Area.GREEN && filled -> "✕"
                    area == Area.GREEN -> "≥${SheetRules.GREEN_MIN[index]}"
                    area == Area.ORANGE && filled -> game.sheet.orange[index].toString()
                    area == Area.ORANGE && SheetRules.ORANGE_MULTIPLIERS[index] > 1 ->
                        "×${SheetRules.ORANGE_MULTIPLIERS[index]}"
                    area == Area.PURPLE && filled -> game.sheet.purple[index].toString()
                    else -> "·"
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (area == Area.GREEN) {
                        Text(
                            text = SheetRules.GREEN_POINTS[index + 1].toString(),
                            fontSize = 10.sp,
                            fontWeight = if (filled) FontWeight.Bold else FontWeight.Normal,
                            color = if (filled) CompanionColors.GreenInk else CompanionColors.InkMuted,
                        )
                    }
                    SheetCellButton(
                        label = label,
                        filled = filled,
                        preprinted = false,
                        legal = legal,
                        suggested = suggested,
                        area = area,
                        onClick = { if (legal) onMarkCell(area, 0) },
                        modifier = Modifier.width(42.dp),
                    )
                    val reward = rewards[index]
                    if (reward != null) {
                        RewardBadge(reward = reward, earned = filled, size = 20.dp)
                    } else {
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetCellButton(
    label: String,
    filled: Boolean,
    preprinted: Boolean,
    legal: Boolean,
    suggested: Boolean,
    area: Area,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = CompanionColors.areaInk(area)
    val shape = RoundedCornerShape(8.dp)
    val bg = when {
        filled && preprinted -> Color(0x18000000)
        filled -> ink.copy(alpha = 0.16f)
        suggested -> CompanionColors.SuggestionGlow
        legal -> Color.White
        else -> Color.White.copy(alpha = 0.65f)
    }
    val borderColor = when {
        suggested -> CompanionColors.SuggestionRing
        legal -> CompanionColors.Pine
        else -> CompanionColors.Border
    }
    val borderWidth = if (suggested || legal) 2.dp else 1.dp

    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(bg)
            .border(borderWidth, borderColor, shape)
            .clickable(enabled = legal, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (filled || legal) FontWeight.Bold else FontWeight.Medium,
            color = when {
                filled -> ink
                legal -> CompanionColors.Pine
                else -> CompanionColors.InkSecondary
            },
        )
    }
}

private fun isSuggested(
    suggestion: Action?,
    area: Area,
    cell: Int,
    isReviewing: Boolean,
): Boolean {
    if (isReviewing || suggestion == null) return false
    return (suggestion is Action.Place && suggestion.area == area && suggestion.cell == cell) ||
        (suggestion is Action.BonusMove && suggestion.area == area && suggestion.cell == cell)
}
