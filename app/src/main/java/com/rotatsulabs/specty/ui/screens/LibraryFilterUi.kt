package com.rotatsulabs.specty.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.ui.design.components.ButtonKind
import com.rotatsulabs.specty.ui.design.components.EmptyState
import com.rotatsulabs.specty.ui.design.components.ExpressiveButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.rotatsulabs.specty.ui.design.Corners
import com.rotatsulabs.specty.ui.design.components.MorphSurface

@get:StringRes
internal val ResultFilter.labelRes: Int
    get() = when (this) {
        ResultFilter.Unchecked -> R.string.filter_unchecked
        ResultFilter.Lossless -> R.string.filter_lossless
        ResultFilter.HiRes -> R.string.verdict_hires
        ResultFilter.NeedsLook -> R.string.filter_needs_look
        ResultFilter.LossyFormat -> R.string.filter_lossy_format
        ResultFilter.Atmos -> R.string.filter_atmos
        ResultFilter.Unclear -> R.string.filter_unclear
    }

/** "All" and one chip for each kind of result the library has; several can be on at once. */
@Composable
internal fun FilterChips(
    selected: Set<ResultFilter>,
    counts: Map<ResultFilter, Int>,
    onToggle: (ResultFilter) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Chip(stringResource(R.string.filter_all), selected.isEmpty(), onClear)
        for (f in ResultFilter.entries) {
            if ((counts[f] ?: 0) == 0 && f !in selected) continue
            Chip(stringResource(f.labelRes), f in selected) { onToggle(f) }
        }
    }
}

/** A chosen chip turns into a filled pill with a tick; the others are outlined. */
@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    MorphSurface(
        Modifier.height(40.dp).semantics { selected = on },
        corners = Corners(if (on) 20.dp else 12.dp),
        color = if (on) scheme.secondaryContainer else Color.Transparent,
        border = if (on) null else BorderStroke(1.dp, scheme.outlineVariant),
        animateColor = true,
        role = Role.Checkbox,
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() },
    ) {
        Row(
            Modifier.fillMaxHeight().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (on) Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** Shown when the chosen kinds leave nothing: says why and offers the way out. */
@Composable
internal fun FilterEmpty(onClear: () -> Unit, modifier: Modifier = Modifier) {
    EmptyState(
        icon = Icons.Rounded.FilterAltOff,
        title = stringResource(R.string.filter_empty_title),
        message = stringResource(R.string.filter_empty_message),
        modifier = modifier,
        action = { ExpressiveButton(stringResource(R.string.filter_clear), onClear, kind = ButtonKind.Tonal) },
    )
}
