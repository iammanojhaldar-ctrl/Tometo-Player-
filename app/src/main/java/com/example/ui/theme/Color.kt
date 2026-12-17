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
        name = "Night & Cyan Neon",
        category = "Dark 5-045 · Night Black · Cyan Neon",
        ratioNote = "Night #030E1B · Surface #102236 · Cloud #F5F7F8 · Cyan #3DF2E0 · Heart #0066FF",
        isDark = true,
        background50 = Color(0xFF030E1B),
        canvasColors = listOf(
            Color(0xFF030914),
            Color(0xFF030E1B),
            Color(0xFF071627)
        ),
        veilColors = listOf(
            Color(0xB3030F21),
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
            Color(0xB8223849),
            Color(0xC70B1B30)
        ),
        primary20 = Color(0xFF102236),
        onPrimary = Color(0xFFF5F7F8),
        text15 = Color(0xFFF5F7F8),
        textSecondary = Color(0xFFD4E4F0),
        textMuted = Color(0xFFC1D3E6),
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
        name = "Mint & Forest Green",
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
            Color(0xB0F7FAF3)
        ),
        primary20 = Color(0xFFAEDFC5),
        onPrimary = Color(0xFF102F22),
        text15 = Color(0xFF102F22),
        textSecondary = Color(0xFF244B3B),
        textMuted = Color(0xFF38584A),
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

    // Optional Course File 02 #104 inspired: Lavender + Tomato Red + Warm Ivory + Charcoal
    val TomatoLavender = TometoPalette(
        id = "tomato_lavender",
        name = "Tomato & Lavender",
        category = "Playful Gen-Z · Course #104",
        ratioNote = "50% Charcoal · 20% Lavender · 15% Ivory · 10% Plum Slate · 5% Tomato Red",
        isDark = true,
        background50 = Color(0xFF121116),
        canvasColors = listOf(Color(0xFF0E0D12), Color(0xFF121116), Color(0xFF1B1825)),
        veilColors = listOf(Color(0x990E0D12), Color(0x40121116), Color(0xD915131C)),
        surfaceElevated = Color(0xFF1D1B24),
        blackSurface = Color(0xFF0B0A0F),
        deckColors = listOf(Color(0xCC272333), Color(0xCC1B1824)),
        sheetColors = listOf(Color(0xF0221E2D), Color(0xF515131C)),
        dockColors = listOf(Color(0xD6242030), Color(0xDE16141E)),
        primary20 = Color(0xFFC4A8FF),
        onPrimary = Color(0xFF121116),
        text15 = Color(0xFFF5F0E6),
        textSecondary = Color(0xFFE0D9EC),
        textMuted = Color(0xFFC0B9CE),
        rail = Color(0xFFA79EB8),
        secondary10 = Color(0xFF342E44),
        onSecondary = Color(0xFFF5F0E6),
        accent5 = Color(0xFFFF6347),
        onAccent = Color(0xFFFFF8F5),
        outlineSubtle = Color(0xFF423B54),
        glassStroke = Color(0x36FFFFFF),
        glint = Color(0x55FFFFFF),
        hoverWash = Color(0x18FFFFFF),
        tomato = SharedTomatoRed,
        heart = SharedElectricBlueHeart,
        heartBed = Color(0xFF181522),
        waveformRest = Color(0x88C0B9CE),
        shadeShadow = Color(0x3808070B)
    )

    // Optional Course File 02 #163 inspired: Burgundy Wine + Antique Gold + Warm Ivory
    val VelvetBurgundy = TometoPalette(
        id = "velvet_burgundy",
        name = "Velvet Burgundy",
        category = "Luxury Warm · Course #163",
        ratioNote = "50% Espresso Noir · 20% Burgundy · 15% Ivory · 10% Taupe Rose · 5% Gold",
        isDark = true,
        background50 = Color(0xFF151013),
        canvasColors = listOf(Color(0xFF100B0E), Color(0xFF151013), Color(0xFF25151B)),
        veilColors = listOf(Color(0x99100B0E), Color(0x40151013), Color(0xD9171014)),
        surfaceElevated = Color(0xFF22181C),
        blackSurface = Color(0xFF0E090C),
        deckColors = listOf(Color(0xCC352028), Color(0xCC1E1519)),
        sheetColors = listOf(Color(0xF02B1C22), Color(0xF5171014)),
        dockColors = listOf(Color(0xD62E1E24), Color(0xDE181115)),
        primary20 = Color(0xFF67192E),
        onPrimary = Color(0xFFF5F0E6),
        text15 = Color(0xFFF5F0E6),
        textSecondary = Color(0xFFE5D7DB),
        textMuted = Color(0xFFCBB9BE),
        rail = Color(0xFFA9949A),
        secondary10 = Color(0xFF452F36),
        onSecondary = Color(0xFFF5F0E6),
        accent5 = Color(0xFFC6A15B),
        onAccent = Color(0xFF151013),
        outlineSubtle = Color(0xFF563B43),
        glassStroke = Color(0x36FFFFFF),
        glint = Color(0x55FFF5E6),
        hoverWash = Color(0x18FFFFFF),
        tomato = SharedTomatoRed,
        heart = SharedElectricBlueHeart,
        heartBed = Color(0xFF1D1318),
        waveformRest = Color(0x88CBB9BE),
        shadeShadow = Color(0x38080507)
    )

    val TometoNoir: TometoPalette get() = NightCyanDark

    val all: List<TometoPalette> = listOf(
        NightCyanDark,
        MintForestLight,
        TomatoLavender,
        VelvetBurgundy
    )

    fun resolve(id: String, isSystemDark: Boolean): TometoPalette = when (id) {
        SYSTEM_AUTO_PALETTE_ID -> if (isSystemDark) NightCyanDark else MintForestLight
        else -> all.firstOrNull { it.id == id } ?: if (isSystemDark) NightCyanDark else MintForestLight
    }
}
