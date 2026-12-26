package com.rotatsulabs.specty.kit

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
class KitColors(
    val primary: Color, val onPrimary: Color, val primaryContainer: Color, val onPrimaryContainer: Color,
    val secondary: Color, val onSecondary: Color, val secondaryContainer: Color, val onSecondaryContainer: Color,
    val tertiary: Color, val onTertiary: Color, val tertiaryContainer: Color, val onTertiaryContainer: Color,
    val good: Color, val onGood: Color, val goodContainer: Color, val onGoodContainer: Color,
    val error: Color, val onError: Color, val errorContainer: Color, val onErrorContainer: Color,
    val background: Color, val onBackground: Color,
    val surface: Color, val onSurface: Color, val onSurfaceVariant: Color,
    val surfaceContainerLow: Color, val surfaceContainer: Color,
    val surfaceContainerHigh: Color, val surfaceContainerHighest: Color,
    val outline: Color, val outlineVariant: Color,
) {
    /** The colour meant for content on [background], or null when [background] is not one of the roles. */
    fun contentFor(background: Color): Color? = when (background) {
        primary -> onPrimary
        secondary -> onSecondary
        tertiary -> onTertiary
        good -> onGood
        error -> onError
        primaryContainer -> onPrimaryContainer
        secondaryContainer -> onSecondaryContainer
        tertiaryContainer -> onTertiaryContainer
        goodContainer -> onGoodContainer
        errorContainer -> onErrorContainer
        this.background -> onBackground
        surface, surfaceContainerLow, surfaceContainer, surfaceContainerHigh, surfaceContainerHighest -> onSurface
        else -> null
    }
}

fun darkKitColors() = KitColors(
    primary = Color(0xFF7FD1E8), onPrimary = Color(0xFF003543),
    primaryContainer = Color(0xFF00505F), onPrimaryContainer = Color(0xFFB5ECF9),
    secondary = Color(0xFFB6CBD2), onSecondary = Color(0xFF0E1316),
    secondaryContainer = Color(0xFF3B4B52), onSecondaryContainer = Color(0xFFD2E7EE),
    tertiary = Color(0xFFBDC2FF), onTertiary = Color(0xFF242A60),
    tertiaryContainer = Color(0xFF3B3F6B), onTertiaryContainer = Color(0xFFDDE0FF),
    good = Color(0xFF7FE0CC), onGood = Color(0xFF00382F),
    goodContainer = Color(0xFF0F3B36), onGoodContainer = Color(0xFFCFF5EC),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E1316), onBackground = Color(0xFFE1E8EB),
    surface = Color(0xFF0E1316), onSurface = Color(0xFFE1E8EB), onSurfaceVariant = Color(0xFFA9B8BF),
    surfaceContainerLow = Color(0xFF131B1F), surfaceContainer = Color(0xFF172025),
    surfaceContainerHigh = Color(0xFF1F2A30), surfaceContainerHighest = Color(0xFF2A3A40),
    outline = Color(0xFF8A999F), outlineVariant = Color(0xFF3F4A4F),
)

fun lightKitColors() = KitColors(
    primary = Color(0xFF006782), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBDE9F7), onPrimaryContainer = Color(0xFF001F28),
    secondary = Color(0xFF4B6269), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCEE6ED), onSecondaryContainer = Color(0xFF061F25),
    tertiary = Color(0xFF5A5C92), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE1E0FF), onTertiaryContainer = Color(0xFF16164B),
    good = Color(0xFF006B5E), onGood = Color(0xFFFFFFFF),
    goodContainer = Color(0xFF9FF2E1), onGoodContainer = Color(0xFF00201B),
    error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF5FAFC), onBackground = Color(0xFF171D1F),
    surface = Color(0xFFF5FAFC), onSurface = Color(0xFF171D1F), onSurfaceVariant = Color(0xFF40484C),
    surfaceContainerLow = Color(0xFFEFF4F7), surfaceContainer = Color(0xFFE9EEF1),
    surfaceContainerHigh = Color(0xFFE3E9EB), surfaceContainerHighest = Color(0xFFDDE3E6),
    outline = Color(0xFF70787C), outlineVariant = Color(0xFFC0C8CC),
)
