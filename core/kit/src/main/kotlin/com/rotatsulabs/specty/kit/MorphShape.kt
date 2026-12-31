package com.rotatsulabs.specty.kit

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.rotatsulabs.specty.morph.Morph
import com.rotatsulabs.specty.morph.ShapeSpec

/** [from] blended into [to] by [progress] at whatever size it is drawn. Progress may overshoot 0..1. */
@Immutable
class MorphShape(private val from: ShapeSpec, private val to: ShapeSpec, private val progress: Float) : Shape {
    private val morph: ThreadLocal<Morph> = ThreadLocal.withInitial { Morph(from, to) }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        // Morph reuses mutable arrays, so each rendering thread gets its own instance. The Path stays local:
        // Outline.Generic retains it after this call and must not observe a later mutation.
        val path = Path()
        morph.get()!!.cubics(progress, size.width, size.height).into(path)
        return Outline.Generic(path)
    }
}

/** Fills [path] with the closed curve of cubic segments a [Morph] produces. */
fun FloatArray.into(path: Path): Path {
    path.rewind()
    path.moveTo(this[0], this[1])
    var i = 2
    while (i + 5 < size) {
        path.cubicTo(this[i], this[i + 1], this[i + 2], this[i + 3], this[i + 4], this[i + 5])
        i += 6
    }
    path.close()
    return path
}
