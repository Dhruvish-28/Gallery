package com.gallery.app.core.designsystem

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Exact continuous-curvature superellipse corners ported from rust-glass `Corner`
 * (crates/rust-glass/src/material.rs & src/gpu/common.wgsl).
 *
 * - Corner::Radius(r): extent = 1.35 * r, exponent = 2.83 (blending to circular when tight)
 * - Corner::Capsule: extent = 1.16 * half, exponent = 2.18 (nearly square stays circular)
 */
sealed class SquircleCorner : Shape {

    data class Radius(val radius: Dp) : SquircleCorner()
    data object Capsule : SquircleCorner()

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width.coerceAtLeast(0.5f)
        val h = size.height.coerceAtLeast(0.5f)
        val half = min(w, h) * 0.5f

        val (rx, ry, n) = when (this) {
            is Capsule -> {
                val ext = min(half * 1.16f, half)
                val extX = (half * 1.16f).coerceAtMost(w * 0.5f)
                val extY = (half * 1.16f).coerceAtMost(h * 0.5f)
                val aspect = (maxOf(w, h) / min(w, h).coerceAtLeast(0.1f)) - 1f
                val k = (aspect.coerceIn(0f, 0.3f)) / 0.3f
                Triple(
                    lerpF(half, extX, k),
                    lerpF(half, extY, k),
                    lerpF(2.0f, 2.18f, k).coerceAtLeast(2.0f.coerceAtMost(ext)),
                )
            }
            is Radius -> {
                val r = with(density) { radius.toPx() }.coerceAtLeast(0.01f)
                val want = r * 1.35f
                val denom = (want - r).coerceAtLeast(0.01f)
                val k = ((half - r).coerceAtLeast(0f) / denom).coerceIn(0f, 1f)
                val e = lerpF(min(r, half), want, k).coerceIn(0.01f, half)
                Triple(e, e, lerpF(2.0f, 2.83f, k))
            }
        }

        val path = buildSquirclePath(Rect(0f, 0f, w, h), rx, ry, n)
        return Outline.Generic(path)
    }

    private fun buildSquirclePath(rect: Rect, rx: Float, ry: Float, n: Float): Path {
        val path = Path()
        val steps = 16
        val invN = 2f / n

        fun sampleCorner(cx: Float, cy: Float, sx: Float, sy: Float, startAngle: Float, endAngle: Float, first: Boolean) {
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val angle = startAngle + (endAngle - startAngle) * t
                val ca = cos(angle)
                val sa = sin(angle)
                val x = cx + sx * rx * sign(ca) * abs(ca).pow(invN)
                val y = cy + sy * ry * sign(sa) * abs(sa).pow(invN)
                if (first && i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
        }

        val pi2 = (Math.PI / 2.0).toFloat()
        // Top-right -> Bottom-right -> Bottom-left -> Top-left
        sampleCorner(rect.right - rx, rect.top + ry, 1f, 1f, -pi2, 0f, first = true)
        sampleCorner(rect.right - rx, rect.bottom - ry, 1f, 1f, 0f, pi2, first = false)
        sampleCorner(rect.left + rx, rect.bottom - ry, 1f, 1f, pi2, pi2 * 2f, first = false)
        sampleCorner(rect.left + rx, rect.top + ry, 1f, 1f, pi2 * 2f, pi2 * 3f, first = false)
        path.close()
        return path
    }

    private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t
}

fun squircle(radiusDp: Dp): Shape = SquircleCorner.Radius(radiusDp)
val CapsuleSquircle: Shape = SquircleCorner.Capsule

/**
 * Convenience helper computing concentric inner corner radius matching `Ui::concentric`.
 */
fun concentricCorner(outerRadius: Dp, padding: Dp, minimum: Dp = 8.dp): Dp =
    (outerRadius - padding).coerceAtLeast(minimum)
