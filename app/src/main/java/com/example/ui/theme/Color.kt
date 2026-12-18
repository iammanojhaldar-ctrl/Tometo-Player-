package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Tometo Player Colour System:
 *  - 3-095 Tomato Red (#E34234) for the smiling glass mascot
 *  - 5-045 Electric Blue (#0066FF) for favorites heart & mascot badge in both themes
 *  - 5-045 Dark Adaptation · Night Black (#030E1B / #0A0A0A), Cyan Neon (#3DF2E0), Cloud White (#F5F7F8)
 *  - 5-041 Light Adaptation · Pale Green White (#F7FAF3), Light Mint (#CFE0C3 / #AEDFC5), Forest Green (#11522E)
 */
data class TometoPalette(
    val id: String,
    val name: String,
    val category: String,
    val ratioNote: String,
    val isDark: Boolean,
    val background50: Color,
    val canvasColors: List<Color>,
    val veilColors: List<Color>,
    val surfaceElevated: Color,
    val blackSurface: Color,
    val deckColors: List<Color>,
    val sheetColors: List<Color>,
    val dockColors: List<Color>,
    val primary20: Color,
    val onPrimary: Color,
    val text15: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val rail: Color,
    val secondary10: Color,
    val onSecondary: Color,
    val accent5: Color,
    val onAccent: Color,
    val outlineSubtle: Color,
    val glassStroke: Color,
    val glint: Color,
    val hoverWash: Color,
    val tomato: Color,
    val heart: Color,
    val heartBed: Color,
    val waveformRest: Color,
    val shadeShadow: Color
)

object TometoPalettes {

    const val SYSTEM_AUTO_PALETTE_ID = "system_auto"
    val SharedTomatoRed = Color(0xFFE34234)
    val SharedElectricBlueHeart = Color(0xFF0066FF)

    // 5-045 Dark Adaptation · Night Black, Cyan Neon, Cloud White
    val NightCyanDark = TometoPalette(
        id = "night_cyan_dark",
        name = "Midnight tide",
        category = "Dark 5-045 · Night Black · Cyan Neon",
        ratioNote = "Night #030E1B · Surface #102236 · Cloud #F5F7F8 · Cyan #3DF2E0 · Heart #0066FF",
        isDark = true,
        background50 = Color(0xFF030E1B),
        canvasColors = listOf(
            Color(0xFF040C1A),
            Color(0xFF030E1B),
            Color(0xFF0A182A)
        ),
        veilColors = listOf(
            Color(0xD7030F21),
            Color(0x28061224),
            Color(0x91071421),
            Color(0xE6071525)
        ),
        surfaceElevated = Color(0xFF102236),
        blackSurface = Color(0xFF0A0A0A),
        deckColors = listOf(
            Color(0x9C254256),
            Color(0xB30D2135),
            Color(0xB5101D30)
        ),
        sheetColors = listOf(
            Color(0xEB182F43),
            Color(0xEE0C1C30)
        ),
        dockColors = listOf(
            Color(0xE51A3144),
            Color(0xEF081729)
        ),
        primary20 = Color(0xFF102236),
        onPrimary = Color(0xFFF5F7F8),
        text15 = Color(0xFFF5F7F8),
        textSecondary = Color(0xFFD4E4F0),
        textMuted = Color(0xFFC1D6E2),
        rail = Color(0xBEA6C3D3),
        secondary10 = Color(0xFF182F43),
        onSecondary = Color(0xFFD4E4F0),
        accent5 = Color(0xFF3DF2E0),
        onAccent = Color(0xFF0A0A0A),
        outlineSubtle = Color(0x32E1F4FF),
        glassStroke = Color(0x36E7FFFF),
        glint = Color(0x6BF3FFFF),
        hoverWash = Color(0x19EDFFFF),
        tomato = SharedTomatoRed,
        heart = SharedElectricBlueHeart,
        heartBed = Color(0xFF0C1C2E),
        waveformRest = Color(0xBEA6C3D3),
        shadeShadow = Color(0x38020612)
    )

    // 5-041 Light Adaptation · Pale Green White, Light Mint, Forest Green
    val MintForestLight = TometoPalette(
        id = "mint_forest_light",
        name = "Mint garden",
        category = "Light 5-041 · Pale Mint · Forest Green",
        ratioNote = "Pale White #F7FAF3 · Mint #CFE0C3 · Deep #102F22 · Forest #11522E · Heart #0066FF",
        isDark = false,
        background50 = Color(0xFFCFE0C3),
        canvasColors = listOf(
            Color(0xFFF7FAF3),
            Color(0xFFCFE0C3),
            Color(0xFFAEDFC5),
            Color(0xFFEFF6E9)
        ),
        veilColors = listOf(
            Color(0xBBF7FAF3),
            Color(0x39CFE0C3),
            Color(0xF0D9F2DE)
        ),
        surfaceElevated = Color(0xFFF7FAF3),
        blackSurface = Color(0xFFF7FAF3),
        deckColors = listOf(
            Color(0xE0FFFFFF),
            Color(0xA6F7FAF3),
            Color(0xBAEDFFF0)
        ),
        sheetColors = listOf(
            Color(0xF2FFFFFF),
            Color(0xEEF1F8ED)
        ),
        dockColors = listOf(
            Color(0xE6FFFEFB),
            Color(0xEAF3FBF2)
        ),
        primary20 = Color(0xFFAEDFC5),
        onPrimary = Color(0xFF102F22),
        text15 = Color(0xFF102F22),
        textSecondary = Color(0xFF244B3B),
        textMuted = Color(0xFF294F3B),
        rail = Color(0xFF577F6D),
        secondary10 = Color(0xFFCFE0C3),
        onSecondary = Color(0xFF102F22),
        accent5 = Color(0xFF11522E),
        onAccent = Color(0xFFF7FAF3),
        outlineSubtle = Color(0x2B11522E),
        glassStroke = Color(0xABFFFFFF),
        glint = Color(0xFFFFFFFF),
        hoverWash = Color(0x1011522E),
        tomato = SharedTomatoRed,
        heart = SharedElectricBlueHeart,
        heartBed = Color(0xFFF7FAF3),
        waveformRest = Color(0xFF577F6D),
        shadeShadow = Color(0x18143A27)
    )

    val TometoNoir: TometoPalette get() = NightCyanDark

    val all = listOf(NightCyanDark, MintForestLight)

    fun resolve(id: String, isSystemDark: Boolean): TometoPalette = when (id) {
        SYSTEM_AUTO_PALETTE_ID -> if (isSystemDark) NightCyanDark else MintForestLight
        else -> all.firstOrNull { it.id == id } ?: if (isSystemDark) NightCyanDark else MintForestLight
    }
}
