package com.rotatsulabs.specty.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import com.rotatsulabs.specty.kit.KitColors
import com.rotatsulabs.specty.kit.KitTheme
import com.rotatsulabs.specty.kit.KitTypography

/** Gives the kit the colours and font of the Material theme the app still runs on, so dynamic colour keeps working. */
@Composable
fun KitFromMaterial(content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val family = MaterialTheme.typography.bodyMedium.fontFamily ?: FontFamily.Default
    KitTheme(
        colors = remember(scheme) { scheme.toKitColors() },
        typography = remember(family) { KitTypography(family) },
        content = content,
    )
}

private fun ColorScheme.toKitColors() = KitColors(
    primary = primary, onPrimary = onPrimary, primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
    secondary = secondary, onSecondary = onSecondary, secondaryContainer = secondaryContainer, onSecondaryContainer = onSecondaryContainer,
    tertiary = tertiary, onTertiary = onTertiary, tertiaryContainer = tertiaryContainer, onTertiaryContainer = onTertiaryContainer,
    good = tertiary, onGood = onTertiary, goodContainer = tertiaryContainer, onGoodContainer = onTertiaryContainer,
    error = error, onError = onError, errorContainer = errorContainer, onErrorContainer = onErrorContainer,
    background = background, onBackground = onBackground,
    surface = surface, onSurface = onSurface, onSurfaceVariant = onSurfaceVariant,
    surfaceContainerLow = surfaceContainerLow, surfaceContainer = surfaceContainer,
    surfaceContainerHigh = surfaceContainerHigh, surfaceContainerHighest = surfaceContainerHighest,
    outline = outline, outlineVariant = outlineVariant,
)
