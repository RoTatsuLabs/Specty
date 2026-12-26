package com.rotatsulabs.specty.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

interface ItemGroupScope {
    /** One item. It receives the shape its position in the group gives it. */
    fun item(content: @Composable (shape: Shape) -> Unit)
}

private fun groupShape(index: Int, count: Int, vertical: Boolean, outer: Dp, inner: Dp): Shape {
    val c = GroupMath.corners(index, count, vertical)
    return RoundedCornerShape(
        topStart = if (c.topStart) outer else inner,
        topEnd = if (c.topEnd) outer else inner,
        bottomEnd = if (c.bottomEnd) outer else inner,
        bottomStart = if (c.bottomStart) outer else inner,
    )
}

private fun collect(content: ItemGroupScope.() -> Unit): List<@Composable (Shape) -> Unit> {
    val items = mutableListOf<@Composable (Shape) -> Unit>()
    object : ItemGroupScope {
        override fun item(content: @Composable (shape: Shape) -> Unit) {
            items += content
        }
    }.content()
    return items
}

/** Items stacked with small gaps. The group has large outer corners and small ones where items meet. */
@Composable
fun ItemColumn(
    modifier: Modifier = Modifier,
    gap: Dp = 2.dp,
    outer: Dp = 24.dp,
    inner: Dp = 4.dp,
    content: ItemGroupScope.() -> Unit,
) {
    val items = collect(content)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
        items.forEachIndexed { index, item -> item(groupShape(index, items.size, vertical = true, outer = outer, inner = inner)) }
    }
}

/** Items side by side with equal widths and the same rounding rule. */
@Composable
fun ItemRow(
    modifier: Modifier = Modifier,
    gap: Dp = 2.dp,
    outer: Dp = 24.dp,
    inner: Dp = 4.dp,
    content: ItemGroupScope.() -> Unit,
) {
    val items = collect(content)
    Row(modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(gap)) {
        items.forEachIndexed { index, item ->
            Box(Modifier.weight(1f).fillMaxHeight()) {
                item(groupShape(index, items.size, vertical = false, outer = outer, inner = inner))
            }
        }
    }
}
