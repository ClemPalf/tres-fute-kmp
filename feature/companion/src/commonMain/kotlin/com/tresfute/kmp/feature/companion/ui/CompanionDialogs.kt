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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tresfute.kmp.core.engine.Area
import com.tresfute.kmp.core.engine.DieStatus
import com.tresfute.kmp.feature.companion.presentation.CompanionEvent
import com.tresfute.kmp.feature.companion.presentation.CompanionModal
import com.tresfute.kmp.feature.companion.presentation.CompanionUiState
import com.tresfute.kmp.feature.companion.presentation.RollRequestKind

@Composable
public fun CompanionDialogs(
    state: CompanionUiState,
    onEvent: (CompanionEvent) -> Unit,
) {
    if (state.rollRequest != null) {
        PhysicalRollDialog(state = state, onEvent = onEvent)
    }

    when (state.activeModal) {
        CompanionModal.NEW_GAME -> NewGameDialog(state = state, onEvent = onEvent)
        CompanionModal.HOW_TO_PLAY -> HowToPlayDialog(onDismiss = { onEvent(CompanionEvent.DismissModal) })
        CompanionModal.BACKUP -> BackupInspectorDialog(state = state, onEvent = onEvent)
        null -> Unit
    }
}

@Composable
private fun PhysicalRollDialog(
    state: CompanionUiState,
    onEvent: (CompanionEvent) -> Unit,
) {
    val isReroll = state.rollRequest == RollRequestKind.REROLL
    val current = state.currentPlayer
    AlertDialog(
        onDismissRequest = { onEvent(CompanionEvent.DismissPhysicalRoll) },
        title = {
            Text(
                text = if (isReroll) "Record the physical reroll" else "What did you roll?",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "${current.name}: enter only the physical dice you just rolled. Kept and platter dice stay fixed." +
                        if (isReroll) " Confirming spends one reroll token." else "",
                    fontSize = 12.sp,
                    color = CompanionColors.InkSecondary,
                )
                current.game.dice.forEach { die ->
                    val available = die.status == DieStatus.AVAILABLE
                    val chosenValue = state.rollInputs[die.color] ?: 0
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CompanionColors.Background)
                            .border(1.dp, CompanionColors.Border, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DieFace(
                                    value = if (available) chosenValue else die.value,
                                    color = die.color,
                                    size = 28.dp,
                                )
                                Text(die.color.displayName, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            if (!available) {
                                Text(
                                    text = "${die.value} · ${die.status.wireName}",
                                    fontSize = 11.sp,
                                    color = CompanionColors.InkMuted,
                                )
                            }
                        }
                        if (available) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                for (v in 1..6) {
                                    val isSelected = chosenValue == v
                                    val shape = RoundedCornerShape(7.dp)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                            .clip(shape)
                                            .background(if (isSelected) CompanionColors.Pine else Color.White)
                                            .border(1.dp, if (isSelected) CompanionColors.Pine else CompanionColors.Border, shape)
                                            .clickable {
                                                onEvent(CompanionEvent.SetPhysicalDieValue(die.color, v))
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = v.toString(),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else CompanionColors.InkPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onEvent(CompanionEvent.ConfirmPhysicalRoll) },
                enabled = state.canConfirmRoll,
                colors = ButtonDefaults.buttonColors(containerColor = CompanionColors.Pine),
            ) {
                Text("Record these dice")
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(CompanionEvent.DismissPhysicalRoll) }) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun NewGameDialog(
    state: CompanionUiState,
    onEvent: (CompanionEvent) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onEvent(CompanionEvent.DismissModal) },
        title = { Text("A fresh sheet. A new possibility.", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Three players · five rounds · enter names in turn order. Player 1 takes the first active turn.",
                    fontSize = 12.sp,
                    color = CompanionColors.InkSecondary,
                )
                for (index in 0 until 3) {
                    OutlinedTextField(
                        value = state.setupNames.getOrElse(index) { "Player ${index + 1}" },
                        onValueChange = { onEvent(CompanionEvent.UpdateSetupName(index, it)) },
                        label = { Text("Player ${index + 1}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onEvent(CompanionEvent.ConfirmNewGame) },
                colors = ButtonDefaults.buttonColors(containerColor = CompanionColors.Pine),
            ) {
                Text("Start paper game")
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(CompanionEvent.DismissModal) }) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun HowToPlayDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Three-player paper companion", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "1. Roll real physical dice, tap Enter physical dice, and record the rolled values.",
                    fontSize = 12.sp,
                    color = CompanionColors.InkPrimary,
                )
                Text(
                    text = "2. Active players keep up to three dice; lower dice move to the silver platter. Passive players each pick from the active player’s platter.",
                    fontSize = 12.sp,
                    color = CompanionColors.InkPrimary,
                )
                Text(
                    text = "3. The on-device neural advisor maximizes expected own final score and forecasts all three players’ final rankings.",
                    fontSize = 12.sp,
                    color = CompanionColors.InkPrimary,
                )
                for (area in Area.entries) {
                    val rule = when (area) {
                        Area.YELLOW -> "Match values in the 4×4 grid; completed columns score points."
                        Area.BLUE -> "Always sum the blue and white dice to mark that number."
                        Area.GREEN -> "Go left to right; each die must meet the space minimum."
                        Area.ORANGE -> "Write any value left to right; multiply on ×2 and ×3 spaces."
                        Area.PURPLE -> "Always write strictly higher than the previous value; reset after 6."
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .size(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(CompanionColors.areaInk(area)),
                        )
                        Text("${area.displayName}: $rule", fontSize = 11.sp, color = CompanionColors.InkSecondary)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = CompanionColors.Pine),
            ) {
                Text("Got it")
            }
        },
    )
}

@Composable
private fun BackupInspectorDialog(
    state: CompanionUiState,
    onEvent: (CompanionEvent) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onEvent(CompanionEvent.DismissModal) },
        title = { Text("Save or restore paper game", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Games autosave locally after every move. Paste a `tres-fute-paper` backup or three-player state export JSON below to restore.",
                    fontSize = 12.sp,
                    color = CompanionColors.InkSecondary,
                )
                OutlinedTextField(
                    value = state.backupJsonDraft,
                    onValueChange = { onEvent(CompanionEvent.UpdateBackupJsonDraft(it)) },
                    label = { Text("Backup JSON") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 200.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onEvent(CompanionEvent.ExportBackupRequested) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Refresh JSON", fontSize = 12.sp)
                    }
                    Button(
                        onClick = { onEvent(CompanionEvent.ImportBackupJson(state.backupJsonDraft)) },
                        colors = ButtonDefaults.buttonColors(containerColor = CompanionColors.Pine),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Restore JSON", fontSize = 12.sp)
                    }
                }
                Text("Recent events", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CompanionColors.InkMuted)
                state.viewedGame.log.takeLast(6).reversed().forEach { line ->
                    Text("• $line", fontSize = 11.sp, color = CompanionColors.InkSecondary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onEvent(CompanionEvent.DismissModal) }) {
                Text("Close")
            }
        },
    )
}
