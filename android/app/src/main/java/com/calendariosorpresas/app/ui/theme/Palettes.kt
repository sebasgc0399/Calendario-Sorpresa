package com.calendariosorpresas.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * A look the builder can choose for a calendar (requirement 8: "quien arma es
 * quien elige el color"); both members see it.
 */
@Immutable
class Palette(
    /** Stored in `calendars/{calendarId}.palette`: never rename a saved id. */
    val id: String,
    /** Name shown in the picker. */
    val label: String,
    val colorScheme: ColorScheme,
    /** Background of a locked day in the grid. */
    val locked: Color,
    /** Content of a locked day and secondary text. */
    val muted: Color,
)

/** Today's look, also used when a calendar has no palette or an unknown one. */
val DefaultPalette: Palette = palette(
    id = "classic",
    label = "Clásico",
    primary = Brand,
    primaryDark = BrandDark,
    paper = Paper,
    ink = Ink,
    muted = Muted,
    locked = Locked,
)

/**
 * Every palette the picker offers, in its order. White on `primary` and
 * `muted` on `locked` keep a contrast of at least 4.5:1 in the new palettes;
 * the classic one is kept exactly as it was.
 */
val Palettes: List<Palette> = listOf(
    DefaultPalette,
    palette(
        id = "rose",
        label = "Rosa",
        primary = Color(0xFFC2185B),
        primaryDark = Color(0xFF880E4F),
        paper = Color(0xFFFFF5F8),
        ink = Color(0xFF33141F),
        muted = Color(0xFF735360),
        locked = Color(0xFFF5D7E2),
    ),
    palette(
        id = "blush",
        label = "Rosa palo",
        primary = Color(0xFFA84868),
        primaryDark = Color(0xFF6E2A42),
        paper = Color(0xFFFFF7F7),
        ink = Color(0xFF2E1A20),
        muted = Color(0xFF70585E),
        locked = Color(0xFFF0DCDF),
    ),
    palette(
        id = "blue",
        label = "Azul",
        primary = Color(0xFF1E5AA8),
        primaryDark = Color(0xFF123B70),
        paper = Color(0xFFF5F8FF),
        ink = Color(0xFF14213A),
        muted = Color(0xFF56627A),
        locked = Color(0xFFDCE4F2),
    ),
    palette(
        id = "sky",
        label = "Celeste",
        primary = Color(0xFF0A6C94),
        primaryDark = Color(0xFF07475F),
        paper = Color(0xFFF3FAFD),
        ink = Color(0xFF10262F),
        muted = Color(0xFF52656E),
        locked = Color(0xFFD5EAF2),
    ),
    palette(
        id = "lavender",
        label = "Lavanda",
        primary = Color(0xFF6B4FA0),
        primaryDark = Color(0xFF45306B),
        paper = Color(0xFFFAF7FE),
        ink = Color(0xFF241B33),
        muted = Color(0xFF655A79),
        locked = Color(0xFFE6DEF3),
    ),
)

/** The palette saved as [id], or [DefaultPalette] when [id] is null or unknown. */
fun paletteById(id: String?): Palette = Palettes.firstOrNull { it.id == id } ?: DefaultPalette

/** Maps a palette's tones onto the same Material 3 roles the classic look uses. */
private fun palette(
    id: String,
    label: String,
    primary: Color,
    primaryDark: Color,
    paper: Color,
    ink: Color,
    muted: Color,
    locked: Color,
) = Palette(
    id = id,
    label = label,
    colorScheme = lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        secondary = primaryDark,
        background = paper,
        onBackground = ink,
        surface = paper,
        onSurface = ink,
        surfaceVariant = locked,
        onSurfaceVariant = muted,
    ),
    locked = locked,
    muted = muted,
)
