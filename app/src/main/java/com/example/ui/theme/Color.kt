package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Ink & Paper Social — Light Palette
val InkPrimary = Color(0xFF1E3A5F)
val InkOnPrimary = Color(0xFFFFFFFF)
val InkPrimaryContainer = Color(0xFFD6E4F5)
val InkOnPrimaryContainer = Color(0xFF0E2340)

val TerracottaSecondary = Color(0xFFD96240)
val TerracottaOnSecondary = Color(0xFFFFFFFF)
val TerracottaContainer = Color(0xFFFCE4DC)
val TerracottaOnSecondaryContainer = Color(0xFF541C0C)

val SageTertiary = Color(0xFF2F7D6D)
val SageOnTertiary = Color(0xFFFFFFFF)
val SageContainer = Color(0xFFD6EFE9)
val SageOnTertiaryContainer = Color(0xFF0E3830)

val AlabasterBackground = Color(0xFFFBF8F3)
val WarmInk = Color(0xFF1D222B)
val WarmSurface = Color(0xFFFFFDF9)
val WarmSurfaceVariant = Color(0xFFF1ECE2)
val WarmOnSurfaceVariant = Color(0xFF5A616E)
val WarmOutline = Color(0xFFD5CFC4)
val WarmOutlineVariant = Color(0xFFE7E1D6)

val WarmSurfaceContainerLowest = Color(0xFFFFFFFF)
val WarmSurfaceContainerLow = Color(0xFFF7F2EA)
val WarmSurfaceContainer = Color(0xFFF1ECE2)
val WarmSurfaceContainerHigh = Color(0xFFEBE4D8)
val WarmSurfaceContainerHighest = Color(0xFFE4DDD0)

// Ink & Paper Social — Dark Palette ("Midnight Desk")
val DarkPrimary = Color(0xFFA7C6F0)
val DarkOnPrimary = Color(0xFF0D2849)
val DarkPrimaryContainer = Color(0xFF1E3A5F)
val DarkOnPrimaryContainer = Color(0xFFD6E4F5)

val DarkSecondary = Color(0xFFF3A189)
val DarkOnSecondary = Color(0xFF4B1809)
val DarkSecondaryContainer = Color(0xFF6B2A16)
val DarkOnSecondaryContainer = Color(0xFFFCE4DC)

val DarkTertiary = Color(0xFF8DD1C2)
val DarkOnTertiary = Color(0xFF08352C)
val DarkTertiaryContainer = Color(0xFF1D5247)
val DarkOnTertiaryContainer = Color(0xFFD6EFE9)

val MidnightBackground = Color(0xFF12151C)
val MidnightOnBackground = Color(0xFFECE8E0)
val MidnightSurface = Color(0xFF181C25)
val MidnightSurfaceVariant = Color(0xFF252B37)
val MidnightOnSurfaceVariant = Color(0xFFB5BCC9)
val MidnightOutline = Color(0xFF414857)
val MidnightOutlineVariant = Color(0xFF2D3340)

val MidnightContainerLowest = Color(0xFF0D1016)
val MidnightContainerLow = Color(0xFF181C25)
val MidnightContainer = Color(0xFF1E232E)
val MidnightContainerHigh = Color(0xFF262C3A)
val MidnightContainerHighest = Color(0xFF303747)

// Note Stationery Paper Tints (Light & Dark)
enum class PaperStyle(
    val key: String,
    val label: String,
    val lightBg: Color,
    val lightBorder: Color,
    val darkBg: Color,
    val darkBorder: Color,
    val swatch: Color
) {
    CREAM(
        key = "cream",
        label = "Cream",
        lightBg = Color(0xFFFFFDF9),
        lightBorder = Color(0xFFE7E0D3),
        darkBg = Color(0xFF1D222D),
        darkBorder = Color(0xFF303847),
        swatch = Color(0xFFFBF6EA)
    ),
    HONEY(
        key = "honey",
        label = "Honey",
        lightBg = Color(0xFFFDF3DC),
        lightBorder = Color(0xFFEDD9AE),
        darkBg = Color(0xFF2A2418),
        darkBorder = Color(0xFF4B3E23),
        swatch = Color(0xFFF7E2B3)
    ),
    SAGE(
        key = "sage",
        label = "Sage",
        lightBg = Color(0xFFEAF4F0),
        lightBorder = Color(0xFFC7DFD6),
        darkBg = Color(0xFF182723),
        darkBorder = Color(0xFF29453D),
        swatch = Color(0xFFC6E2D7)
    ),
    CLAY(
        key = "clay",
        label = "Clay",
        lightBg = Color(0xFFFAEDE8),
        lightBorder = Color(0xFFEBCBC0),
        darkBg = Color(0xFF2B1E1B),
        darkBorder = Color(0xFF4C312B),
        swatch = Color(0xFFF0CCC0)
    ),
    SKY(
        key = "sky",
        label = "Sky",
        lightBg = Color(0xFFEAF1F9),
        lightBorder = Color(0xFFC7D8EC),
        darkBg = Color(0xFF192230),
        darkBorder = Color(0xFF2D3E58),
        swatch = Color(0xFFC5D8F0)
    );

    companion object {
        fun fromKey(key: String): PaperStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CREAM
    }
}

val AvatarSwatches = listOf(
    "#1E3A5F", // Indigo Ink
    "#D96240", // Terracotta
    "#2F7D6D", // Sage Teal
    "#8C4A6B", // Plum Berry
    "#B87D28", // Ochre Gold
    "#47639C", // Slate Blue
    "#5E6F4E", // Olive Moss
    "#A64D4D"  // Rose Brick
)
