package com.tresfute.kmp.feature.companion.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tresfute.kmp.core.engine.BonusTarget
import com.tresfute.kmp.core.engine.DieColor
import com.tresfute.kmp.core.engine.Reward

private val PIP_LAYOUTS: Map<Int, List<Pair<Float, Float>>> = mapOf(
    1 to listOf(0.5f to 0.5f),
    2 to listOf(0.27f to 0.27f, 0.73f to 0.73f),
    3 to listOf(0.27f to 0.27f, 0.5f to 0.5f, 0.73f to 0.73f),
    4 to listOf(0.27f to 0.27f, 0.73f to 0.27f, 0.27f to 0.73f, 0.73f to 0.73f),
    5 to listOf(0.27f to 0.27f, 0.73f to 0.27f, 0.5f to 0.5f, 0.27f to 0.73f, 0.73f to 0.73f),
    6 to listOf(
        0.27f to 0.24f,
        0.73f to 0.24f,
        0.27f to 0.50f,
        0.73f to 0.50f,
        0.27f to 0.76f,
        0.73f to 0.76f,
    ),
)

@Composable
public fun DieFace(
    value: Int,
    color: DieColor,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val fill = CompanionColors.dieFill(color)
    val pipColor = CompanionColors.diePip(color)
    val borderColor = if (color == DieColor.WHITE) CompanionColors.Border else Color(0x24000000)
    val corner = RoundedCornerShape(if (size >= 40.dp) 10.dp else 7.dp)

    Box(
        modifier = modifier
            .size(size)
            .clip(corner)
            .background(fill)
            .border(1.dp, borderColor, corner),
        contentAlignment = Alignment.Center,
    ) {
        if (value !in 1..6) {
            Text(
                text = "?",
                color = pipColor.copy(alpha = 0.75f),
                fontSize = if (size >= 40.dp) 18.sp else 12.sp,
                fontWeight = FontWeight.Bold,
            )
        } else {
            Canvas(modifier = Modifier.size(size)) {
                val radius = this.size.minDimension * 0.095f
                val coords = PIP_LAYOUTS[value].orEmpty()
                for ((rx, ry) in coords) {
                    drawCircle(
                        color = pipColor,
                        radius = radius,
                        center = Offset(this.size.width * rx, this.size.height * ry),
                    )
                }
            }
        }
    }
}

@Composable
public fun FoxIcon(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    tint: Color = CompanionColors.OrangeInk,
) {
    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 24f
        val sy = this.size.height / 24f
        val stroke = Stroke(width = 1.8f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val outline = Path().apply {
            moveTo(3f * sx, 3f * sy)
            lineTo(9f * sx, 7f * sy)
            lineTo(15f * sx, 7f * sy)
            lineTo(21f * sx, 3f * sy)
            lineTo(20f * sx, 14f * sy)
            lineTo(12f * sx, 21f * sy)
            lineTo(4f * sx, 14f * sy)
            close()
        }
        drawPath(outline, color = tint, style = stroke)
        drawLine(tint, Offset(9f * sx, 7f * sy), Offset(4f * sx, 14f * sy), strokeWidth = 1.4f * sx)
        drawLine(tint, Offset(15f * sx, 7f * sy), Offset(20f * sx, 14f * sy), strokeWidth = 1.4f * sx)
        drawCircle(tint, radius = 1.2f * sx, center = Offset(9f * sx, 11.5f * sy))
        drawCircle(tint, radius = 1.2f * sx, center = Offset(15f * sx, 11.5f * sy))
        drawCircle(tint, radius = 1.4f * sx, center = Offset(12f * sx, 18f * sy))
    }
}

@Composable
public fun RewardBadge(
    reward: Reward,
    earned: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
) {
    val bg: Color
    val ink: Color
    val label: String?
    when (reward) {
        Reward.Reroll -> {
            bg = Color(0xFFEDF1EA)
            ink = CompanionColors.Pine
            label = "↻"
        }

        Reward.Extra -> {
            bg = CompanionColors.Pine
            ink = Color.White
            label = "+1"
        }

        Reward.Fox -> {
            bg = CompanionColors.OrangeBg
            ink = CompanionColors.OrangeInk
            label = null
        }

        is Reward.BonusReward -> {
            val area = reward.bonus.area.toAreaOrNull()
            bg = if (area != null) CompanionColors.areaBackground(area) else CompanionColors.SageTint
            ink = if (area != null) CompanionColors.areaInk(area) else CompanionColors.Pine
            label = reward.bonus.value?.toString() ?: if (reward.bonus.area == BonusTarget.ANY) "★" else "✕"
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .alpha(if (earned) 0.42f else 1f)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, ink.copy(alpha = 0.25f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (reward is Reward.Fox) {
            FoxIcon(size = size * 0.62f, tint = ink)
        } else {
            Text(
                text = label.orEmpty(),
                color = ink,
                fontSize = if (size >= 24.dp) 10.sp else 9.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
