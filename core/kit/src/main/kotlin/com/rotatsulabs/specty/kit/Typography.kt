package com.rotatsulabs.specty.kit

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
class KitTypography(private val fontFamily: FontFamily = FontFamily.Default) {
    private fun style(size: Int, line: Int, weight: FontWeight) =
        TextStyle(fontFamily = fontFamily, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

    val headlineMedium = style(28, 36, FontWeight.ExtraBold)
    val headlineSmall = style(24, 32, FontWeight.ExtraBold)
    val titleLarge = style(22, 28, FontWeight.ExtraBold)
    val titleMedium = style(16, 24, FontWeight.Bold)
    val titleSmall = style(14, 20, FontWeight.Bold)
    val bodyLarge = style(16, 24, FontWeight.Normal)
    val bodyMedium = style(14, 20, FontWeight.Normal)
    val bodySmall = style(12, 16, FontWeight.Normal)
    val labelLarge = style(14, 20, FontWeight.SemiBold)
    val labelMedium = style(12, 16, FontWeight.Bold)
    val labelSmall = style(11, 16, FontWeight.Medium)
}
