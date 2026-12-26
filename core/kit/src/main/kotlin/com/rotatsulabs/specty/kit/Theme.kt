package com.rotatsulabs.specty.kit

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

val LocalKitColors = staticCompositionLocalOf { darkKitColors() }
val LocalKitTypography = staticCompositionLocalOf { KitTypography() }
val LocalKitShapes = staticCompositionLocalOf { KitShapes() }
val LocalContentColor = compositionLocalOf { Color.Unspecified }
val LocalTextStyle = compositionLocalOf { TextStyle.Default }

object Kit {
    val colors: KitColors
        @Composable @ReadOnlyComposable get() = LocalKitColors.current

    val typography: KitTypography
        @Composable @ReadOnlyComposable get() = LocalKitTypography.current

    val shapes: KitShapes
        @Composable @ReadOnlyComposable get() = LocalKitShapes.current
}

@Composable
fun KitTheme(
    colors: KitColors = if (isSystemInDarkTheme()) darkKitColors() else lightKitColors(),
    typography: KitTypography = KitTypography(),
    shapes: KitShapes = KitShapes(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalKitColors provides colors,
        LocalKitTypography provides typography,
        LocalKitShapes provides shapes,
        LocalContentColor provides colors.onSurface,
        LocalTextStyle provides typography.bodyMedium,
        content = content,
    )
}

@Composable
@ReadOnlyComposable
fun contentColorFor(background: Color): Color = Kit.colors.contentFor(background) ?: LocalContentColor.current
