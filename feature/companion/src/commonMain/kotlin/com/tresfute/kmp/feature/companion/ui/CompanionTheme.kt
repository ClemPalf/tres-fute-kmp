package com.tresfute.kmp.feature.companion.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.tresfute.kmp.core.engine.Area
import com.tresfute.kmp.core.engine.DieColor

/**
 * Editorial botanical paper-sheet palette inspired by the original Paper Companion.
 */
public object CompanionColors {
    public val Background: Color = Color(0xFFF6F7F3)
    public val Surface: Color = Color(0xFFFAFBF7)
    public val CardSurface: Color = Color(0xFFFFFFFF)
    public val AdvisorBgStart: Color = Color(0xFFFDFEF9)
    public val AdvisorBgEnd: Color = Color(0xFFF0F5ED)
    public val Border: Color = Color(0xFFE0E6DA)
    public val BorderSubtle: Color = Color(0xFFEAEFE5)

    public val InkPrimary: Color = Color(0xFF293B33)
    public val InkSecondary: Color = Color(0xFF5D7063)
    public val InkMuted: Color = Color(0xFF839185)

    public val Pine: Color = Color(0xFF2D5140)
    public val PineDark: Color = Color(0xFF31533C)
    public val Sage: Color = Color(0xFF839B6E)
    public val SageTint: Color = Color(0xFFE6EEDF)
    public val SuggestionRing: Color = Color(0xFF2F693C)
    public val SuggestionGlow: Color = Color(0x284D8653)
    public val DangerInk: Color = Color(0xFF97553E)

    public val YellowBg: Color = Color(0xFFFCF3D8)
    public val YellowInk: Color = Color(0xFF98741D)
    public val YellowDie: Color = Color(0xFFF2C94C)

    public val BlueBg: Color = Color(0xFFE8F2FA)
    public val BlueInk: Color = Color(0xFF457798)
    public val BlueDie: Color = Color(0xFF4A90C2)

    public val GreenBg: Color = Color(0xFFEAF2E8)
    public val GreenInk: Color = Color(0xFF5F8659)
    public val GreenDie: Color = Color(0xFF5D9B5B)

    public val OrangeBg: Color = Color(0xFFFCF0E4)
    public val OrangeInk: Color = Color(0xFFBD8551)
    public val OrangeDie: Color = Color(0xFFE08843)

    public val PurpleBg: Color = Color(0xFFF1EAF5)
    public val PurpleInk: Color = Color(0xFF9272A7)
    public val PurpleDie: Color = Color(0xFF8B63A8)

    public val WhiteDie: Color = Color(0xFFFFFFFF)
    public val WhiteDieInk: Color = Color(0xFF293B33)

    public val PlayerColors: List<Color> = listOf(
        Color(0xFF2D5140),
        Color(0xFF457798),
        Color(0xFFBD8551),
    )

    public fun areaBackground(area: Area): Color = when (area) {
        Area.YELLOW -> YellowBg
        Area.BLUE -> BlueBg
        Area.GREEN -> GreenBg
        Area.ORANGE -> OrangeBg
        Area.PURPLE -> PurpleBg
    }

    public fun areaInk(area: Area): Color = when (area) {
        Area.YELLOW -> YellowInk
        Area.BLUE -> BlueInk
        Area.GREEN -> GreenInk
        Area.ORANGE -> OrangeInk
        Area.PURPLE -> PurpleInk
    }

    public fun dieFill(color: DieColor): Color = when (color) {
        DieColor.YELLOW -> YellowDie
        DieColor.BLUE -> BlueDie
        DieColor.GREEN -> GreenDie
        DieColor.ORANGE -> OrangeDie
        DieColor.PURPLE -> PurpleDie
        DieColor.WHITE -> WhiteDie
    }

    public fun diePip(color: DieColor): Color = when (color) {
        DieColor.YELLOW -> Color(0xFF4A3808)
        DieColor.WHITE -> WhiteDieInk
        else -> Color.White
    }
}

private val CompanionColorScheme = lightColorScheme(
    primary = CompanionColors.Pine,
    onPrimary = Color.White,
    primaryContainer = CompanionColors.SageTint,
    onPrimaryContainer = CompanionColors.Pine,
    secondary = CompanionColors.Sage,
    onSecondary = Color.White,
    background = CompanionColors.Background,
    onBackground = CompanionColors.InkPrimary,
    surface = CompanionColors.Surface,
    onSurface = CompanionColors.InkPrimary,
    surfaceVariant = CompanionColors.AdvisorBgEnd,
    onSurfaceVariant = CompanionColors.InkSecondary,
    outline = CompanionColors.Border,
    error = CompanionColors.DangerInk,
)

@Composable
public fun CompanionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CompanionColorScheme,
        content = content,
    )
}
