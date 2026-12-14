package com.calendariosorpresas.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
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
    /** A dark background with light text: the system bars then get light icons. */
    val isDark: Boolean,
    /** The almanac's sheet, band and notebook, in this palette's tones. */
    val almanac: AlmanacTones,
)

/** Gold accent of the special days' border (`tertiary`) for the warm palettes. */
private val Gold = Color(0xFF8C6400)

/** Amber accent of the special days' border (`tertiary`) for the blue palettes. */
private val Amber = Color(0xFFA15C00)

/** Light gold accent of the special days' border (`tertiary`) for the dark palettes. */
private val LightGold = Color(0xFFE5B54A)

/** Dark text on [LightGold]. */
private val OnLightGold = Color(0xFF3F2E00)

/** The classic look, also used when a calendar has no palette or an unknown one. */
val DefaultPalette: Palette = palette(
    id = "classic",
    label = "Clásico",
    isDark = false,
    primary = Brand,
    onPrimary = Color.White,
    secondary = BrandDark,
    accent = Gold,
    onAccent = Color.White,
    paper = Paper,
    ink = Ink,
    muted = Muted,
    locked = Locked,
)

/**
 * Every palette the picker offers, in its order: the light ones, then the dark
 * ones (answer 39 took out "Rosa" and "Rosa palo", ids `rose` and `blush`; a
 * calendar that still has one shows [DefaultPalette]).
 *
 * WCAG contrast in each one (sRGB, measured on 2026-12-08): `onPrimary` on
 * `primary` and on `secondary`, `ink` on `paper`, on `locked` and on the
 * selected segment (`secondaryContainer`), `muted` on `paper` and on `locked`,
 * and `primary`, `secondary` and `error` as text on `paper` and on the dialogs'
 * container all reach at least 4.5:1; the special-day accent (`tertiary`) and
 * the outline at least 3:1 on `locked` and on `paper`. The dark palettes reach
 * 5.2:1 or more on every one of these pairs. `PaletteContrastTest` holds every
 * palette to the button set's checks (UX batch F1): the outline at 3:1 on the
 * paper, `onPrimary` at 4.5:1 on a busy Primary (85 % over the paper) and
 * `onSurfaceVariant` at 4.5:1 on `surfaceVariant`, a disabled Primary.
 */
val Palettes: List<Palette> = listOf(
    DefaultPalette,
    palette(
        id = "blue",
        label = "Azul",
        isDark = false,
        primary = Color(0xFF1E5AA8),
        onPrimary = Color.White,
        secondary = Color(0xFF123B70),
        accent = Amber,
        onAccent = Color.White,
        paper = Color(0xFFF5F8FF),
        ink = Color(0xFF14213A),
        muted = Color(0xFF56627A),
        locked = Color(0xFFDCE4F2),
    ),
    palette(
        id = "sky",
        label = "Celeste",
        isDark = false,
        // 0xFF0A6C94 until F1: white on its busy Primary (85 % over the paper) was 4.39:1; 3 % darker reaches 4.5.
        primary = Color(0xFF0A6990),
        onPrimary = Color.White,
        secondary = Color(0xFF07475F),
        accent = Amber,
        onAccent = Color.White,
        paper = Color(0xFFF3FAFD),
        ink = Color(0xFF10262F),
        muted = Color(0xFF52656E),
        locked = Color(0xFFD5EAF2),
    ),
    palette(
        id = "lavender",
        label = "Lavanda",
        isDark = false,
        primary = Color(0xFF6B4FA0),
        onPrimary = Color.White,
        secondary = Color(0xFF45306B),
        accent = Gold,
        onAccent = Color.White,
        paper = Color(0xFFFAF7FE),
        ink = Color(0xFF241B33),
        muted = Color(0xFF655A79),
        locked = Color(0xFFE6DEF3),
    ),
    // The dark palettes: an open day is a light tile with dark text, a locked
    // day a dark one, and the special-day border is a light gold.
    palette(
        id = "black",
        label = "Negro",
        isDark = true,
        primary = Color(0xFFECE6DC),
        onPrimary = Color(0xFF1A1A1A),
        secondary = Color(0xFFC8C0B4),
        accent = LightGold,
        onAccent = OnLightGold,
        paper = Color(0xFF0E0E10),
        ink = Color(0xFFF3F1EE),
        muted = Color(0xFFB7B3B8),
        locked = Color(0xFF2A2A2E),
    ),
    palette(
        id = "green",
        label = "Verde",
        isDark = true,
        primary = Color(0xFF86D6A3),
        onPrimary = Color(0xFF00391F),
        secondary = Color(0xFFB9E8C8),
        accent = LightGold,
        onAccent = OnLightGold,
        paper = Color(0xFF0F1E17),
        ink = Color(0xFFE5F2EA),
        muted = Color(0xFFA6C3B2),
        locked = Color(0xFF21392D),
    ),
    palette(
        id = "gray",
        label = "Gris",
        isDark = true,
        primary = Color(0xFFBFCBD8),
        onPrimary = Color(0xFF1F2A36),
        secondary = Color(0xFFD9E0E8),
        accent = LightGold,
        onAccent = OnLightGold,
        paper = Color(0xFF272A2F),
        ink = Color(0xFFEEF1F4),
        muted = Color(0xFFBFC5CC),
        locked = Color(0xFF3D4148),
    ),
    palette(
        id = "red",
        label = "Rojo",
        isDark = true,
        primary = Color(0xFFFF9EA3),
        onPrimary = Color(0xFF5C0B16),
        secondary = Color(0xFFFFC9CB),
        accent = LightGold,
        onAccent = OnLightGold,
        paper = Color(0xFF1F0D10),
        ink = Color(0xFFF8E8E9),
        muted = Color(0xFFD2AFB2),
        locked = Color(0xFF40222A),
    ),
)

/** The palette saved as [id], or [DefaultPalette] when [id] is null or unknown (also a removed one). */
fun paletteById(id: String?): Palette = Palettes.firstOrNull { it.id == id } ?: DefaultPalette

/**
 * Maps a palette's tones onto the Material 3 roles the screens use, so every
 * component follows it: the containers of dialogs and sheets go from [paper]
 * to [locked], and the selected segment of a switch (`secondaryContainer`) is
 * [locked] tinted with a quarter of [primary].
 */
private fun palette(
    id: String,
    label: String,
    isDark: Boolean,
    primary: Color,
    onPrimary: Color,
    secondary: Color,
    accent: Color,
    onAccent: Color,
    paper: Color,
    ink: Color,
    muted: Color,
    locked: Color,
): Palette {
    val selected = mix(locked, primary, 0.25f)
    val outlineVariant = mix(locked, muted, 0.3f)
    val low = mix(paper, locked, 0.3f)
    val container = mix(paper, locked, 0.5f)
    val high = mix(paper, locked, 0.7f)
    val scheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            secondary = secondary,
            onSecondary = onPrimary,
            secondaryContainer = selected,
            onSecondaryContainer = ink,
            tertiary = accent,
            onTertiary = onAccent,
            background = paper,
            onBackground = ink,
            surface = paper,
            onSurface = ink,
            surfaceVariant = locked,
            onSurfaceVariant = muted,
            outline = muted,
            outlineVariant = outlineVariant,
            // A toast over the page («Actualizando…»): the ink, with the paper's words.
            inverseSurface = ink,
            inverseOnSurface = paper,
            surfaceDim = paper,
            surfaceBright = locked,
            surfaceContainerLowest = paper,
            surfaceContainerLow = low,
            surfaceContainer = container,
            surfaceContainerHigh = high,
            surfaceContainerHighest = locked,
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            secondary = secondary,
            onSecondary = onPrimary,
            secondaryContainer = selected,
            onSecondaryContainer = ink,
            tertiary = accent,
            onTertiary = onAccent,
            background = paper,
            onBackground = ink,
            surface = paper,
            onSurface = ink,
            surfaceVariant = locked,
            onSurfaceVariant = muted,
            outline = muted,
            outlineVariant = outlineVariant,
            inverseSurface = ink,
            inverseOnSurface = paper,
            surfaceDim = locked,
            surfaceBright = paper,
            surfaceContainerLowest = paper,
            surfaceContainerLow = low,
            surfaceContainer = container,
            surfaceContainerHigh = high,
            surfaceContainerHighest = locked,
        )
    }
    return Palette(
        id = id,
        label = label,
        colorScheme = scheme,
        locked = locked,
        muted = muted,
        isDark = isDark,
        almanac = almanacTones(
            isDark = isDark,
            primary = primary,
            secondary = secondary,
            paper = paper,
            ink = ink,
            muted = muted,
            locked = locked,
        ),
    )
}

/** [from] moved [fraction] of the way to [to], channel by channel in sRGB (the space the contrast figures use). */
internal fun mix(from: Color, to: Color, fraction: Float) = Color(
    red = from.red + (to.red - from.red) * fraction,
    green = from.green + (to.green - from.green) * fraction,
    blue = from.blue + (to.blue - from.blue) * fraction,
)
