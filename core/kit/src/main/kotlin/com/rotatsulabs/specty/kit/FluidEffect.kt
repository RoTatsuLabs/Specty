package com.rotatsulabs.specty.kit

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import kotlin.math.max

/** The shader needs Android 13. */
@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
val fluidSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** Whether controls behave as fluid. Has no effect below Android 13. */
val LocalFluid = staticCompositionLocalOf { false }

/** The fluid shapes that can reach each other. Null where nothing is shared. */
val LocalFluidField = staticCompositionLocalOf<FluidField?> { null }

/**
 * One drop of fluid: a rounded rectangle in pixels. [reach] is how far it stretches out to join another one; at 0 it
 * keeps to itself unless that other one reaches for it.
 */
data class FluidPiece(val rect: Rect, val radius: Float, val color: Color, val reach: Float = 0f)

/** Every fluid shape on screen, in window coordinates, so that one reacts when another comes near. */
class FluidField {
    private val shapes = mutableStateMapOf<Any, List<FluidPiece>>()

    fun put(key: Any, pieces: List<FluidPiece>) {
        if (shapes[key] != pieces) shapes[key] = pieces
    }

    fun remove(key: Any) {
        shapes.remove(key)
    }

    fun others(key: Any): List<FluidPiece> = shapes.entries.filter { it.key !== key }.flatMap { it.value }
}

/**
 * Draws [pieces] behind this element's content as one fluid: pieces that come within reach run into each other, and
 * into the pieces of other elements in the same [FluidField]. When [enabled] is false nothing changes.
 */
@Composable
fun Modifier.fluid(enabled: Boolean, pieces: DrawScope.() -> List<FluidPiece>): Modifier {
    if (!enabled || !fluidSupported) return this
    val field = LocalFluidField.current
    val renderer = remember { FluidRenderer() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(field) {
        onDispose { field?.remove(renderer) }
    }
    return onGloballyPositioned { origin = it.positionInWindow() }.drawBehind {
        val own = pieces().filter { it.rect.width >= 1f && it.rect.height >= 1f }
        field?.put(renderer, own.map { it.copy(rect = it.rect.translate(origin)) })
        val others = field?.others(renderer).orEmpty()
            .map { it.copy(rect = it.rect.translate(-origin)) }
            .filter { other -> own.any { it.reaches(other) } }
        with(renderer) { draw(own, others) }
    }
}

/** Near enough to join, and not simply the same spot on a screen underneath. */
private fun FluidPiece.reaches(other: FluidPiece): Boolean {
    val dx = max(0f, max(other.rect.left - rect.right, rect.left - other.rect.right))
    val dy = max(0f, max(other.rect.top - rect.bottom, rect.top - other.rect.bottom))
    val reach = max(reach, other.reach)
    if (dx * dx + dy * dy > reach * reach) return false
    val shared = rect.intersect(other.rect)
    if (shared.width <= 0f || shared.height <= 0f) return true
    val area = max(rect.width * rect.height, other.rect.width * other.rect.height)
    return shared.width * shared.height < area * 0.6f
}

private const val MaxPieces = 8

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class FluidRenderer {
    private val shader = RuntimeShader(FluidSource)
    private val brush = ShaderBrush(shader)
    private val centers = FloatArray(MaxPieces * 2)
    private val halves = FloatArray(MaxPieces * 2)
    private val radii = FloatArray(MaxPieces)
    private val reaches = FloatArray(MaxPieces)
    private val colors = FloatArray(MaxPieces * 4)

    /**
     * Paints this element's share of the fluid: what is nearer to [own] than to [others], which paint themselves.
     * Nothing is painted inside the first [hollow] of [own].
     */
    fun DrawScope.draw(own: List<FluidPiece>, others: List<FluidPiece>, hollow: Int = 0) {
        val mine = own.take(MaxPieces)
        if (mine.isEmpty()) return
        val all = mine + others.take(MaxPieces - mine.size)
        all.forEachIndexed { i, piece ->
            centers[i * 2] = piece.rect.center.x
            centers[i * 2 + 1] = piece.rect.center.y
            halves[i * 2] = piece.rect.width / 2f
            halves[i * 2 + 1] = piece.rect.height / 2f
            radii[i] = piece.radius
            reaches[i] = piece.reach
            colors[i * 4] = piece.color.red
            colors[i * 4 + 1] = piece.color.green
            colors[i * 4 + 2] = piece.color.blue
            colors[i * 4 + 3] = piece.color.alpha
        }
        shader.setIntUniform("own", mine.size)
        shader.setIntUniform("hollow", hollow)
        shader.setIntUniform("count", all.size)
        shader.setFloatUniform("centers", centers)
        shader.setFloatUniform("halves", halves)
        shader.setFloatUniform("radii", radii)
        shader.setFloatUniform("reaches", reaches)
        shader.setFloatUniform("colors", colors)

        // A neck never bulges past a quarter of the reach.
        val spill = all.maxOf { it.reach } / 4f + 2f
        val left = mine.minOf { it.rect.left } - spill
        val top = mine.minOf { it.rect.top } - spill
        val right = mine.maxOf { it.rect.right } + spill
        val bottom = mine.maxOf { it.rect.bottom } + spill
        // The neck toward a neighbour lies outside this element's own pieces.
        val far = others.fold(Rect(left, top, right, bottom)) { area, other ->
            Rect(
                minOf(area.left, other.rect.left), minOf(area.top, other.rect.top),
                maxOf(area.right, other.rect.right), maxOf(area.bottom, other.rect.bottom),
            )
        }
        drawRect(brush, Offset(far.left, far.top), Size(far.width, far.height))
    }
}

/**
 * The pieces are signed distance fields (positive inside). This element's pieces make one surface and the neighbours'
 * another; the two are joined smoothly, and each side paints only the half nearer to itself, so nothing is laid twice.
 */
private const val FluidSource = """
uniform int own;
uniform int hollow;
uniform int count;
uniform float2 centers[8];
uniform float2 halves[8];
uniform float radii[8];
uniform float reaches[8];
uniform float4 colors[8];

float piece(float2 p, float2 h, float r) {
    r = clamp(r, 0.0, min(h.x, h.y));
    float2 q = abs(p) - h + r;
    return -(length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r);
}

float share(float a, float b, float k) {
    if (k <= 0.0) {
        return b > a ? 1.0 : 0.0;
    }
    return clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
}

half4 main(float2 point) {
    float a = -100000.0;
    float b = -100000.0;
    float reachA = 0.0;
    float reachB = 0.0;
    float within = -100000.0;
    float4 colorA = float4(0.0);
    float4 colorB = float4(0.0);
    for (int i = 0; i < 8; i++) {
        if (i >= count) break;
        float d = piece(point - centers[i], halves[i], radii[i]);
        if (i < hollow) {
            within = max(within, d);
        }
        if (i < own) {
            float k = max(reachA, reaches[i]);
            float h = share(a, d, k);
            a = mix(a, d, h) + k * h * (1.0 - h);
            reachA = mix(reachA, reaches[i], h);
            colorA = mix(colorA, colors[i], h);
        } else {
            float k = max(reachB, reaches[i]);
            float h = share(b, d, k);
            b = mix(b, d, h) + k * h * (1.0 - h);
            reachB = mix(reachB, reaches[i], h);
            colorB = mix(colorB, colors[i], h);
        }
    }
    if (b > a) {
        return half4(0.0);
    }
    float d = a;
    float4 color = colorA;
    if (count > own) {
        float k = max(reachA, reachB);
        float h = share(a, b, k);
        d = mix(a, b, h) + k * h * (1.0 - h);
        color = mix(colorA, colorB, h);
    }
    float cover = clamp(d + 0.5, 0.0, 1.0) * clamp(0.5 - b, 0.0, 1.0) * clamp(0.5 - within, 0.0, 1.0);
    return half4(half3(color.rgb), 1.0) * half(color.a * cover);
}
"""
