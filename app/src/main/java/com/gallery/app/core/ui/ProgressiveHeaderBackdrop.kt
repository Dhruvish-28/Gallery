package com.gallery.app.core.ui

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gallery.app.core.designsystem.LocalIsDarkTheme
import com.gallery.app.core.designsystem.LocalRustGlassSettings
import com.gallery.app.core.designsystem.wallpaperTopColor

/**
 * Reusable edge-to-edge progressive blur header strip for Timeline, Collections, and Studio.
 *
 * - Android 12+ (API 31+) with Reduce Transparency off: blurs only the header strip on the GPU
 *   by sampling the provided [contentLayer] with a RenderEffect blur and fading it seamlessly to
 *   zero opacity with `BlendMode.DstIn` (no visible line or edge, zero CPU bitmaps).
 * - Android < 12 or when Reduce Transparency is on (or [blurEnabled] is false): renders only
 *   the soft gradient tint from the current wallpaper's top color (pure #000000 on OLED Black).
 */
@Composable
fun ProgressiveHeaderBackdrop(
    headerHeight: Dp,
    contentLayer: GraphicsLayer?,
    modifier: Modifier = Modifier,
    blurEnabled: Boolean = true,
    blurRadius: Dp = 20.dp,
    tintAlphaMax: Float? = null,
) {
    val settings = LocalRustGlassSettings.current
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val topColor = wallpaperTopColor(settings.wallpaper, isDark)
    val useGpuBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        blurEnabled &&
        !settings.reduceTransparency &&
        contentLayer != null

    val effectiveTopAlpha = tintAlphaMax ?: when {
        settings.reduceTransparency -> 0.98f
        isDark -> 0.92f
        else -> 0.94f
    }

    val blurPx = with(density) { blurRadius.toPx() }
    val blurEffect = remember(blurPx, useGpuBlur) {
        if (useGpuBlur && blurPx > 0.5f) {
            RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        } else {
            null
        }
    }

    // Soft progressive alpha mask fading blurred pixels out with zero visible cutoff edge
    val maskBrush = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color.White,
                0.48f to Color.White,
                0.72f to Color.White.copy(alpha = 0.62f),
                0.88f to Color.White.copy(alpha = 0.22f),
                1.00f to Color.Transparent,
            ),
        )
    }

    // Soft tint fading from the current wallpaper's top color (pure #000000 on OLED Default)
    val tintBrush = remember(topColor, effectiveTopAlpha) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to topColor.copy(alpha = effectiveTopAlpha),
                0.45f to topColor.copy(alpha = effectiveTopAlpha * 0.76f),
                0.76f to topColor.copy(alpha = effectiveTopAlpha * 0.30f),
                1.00f to Color.Transparent,
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(headerHeight)
            .clipToBounds(),
    ) {
        if (useGpuBlur && blurEffect != null) {
            // Layer 1: GPU-blurred clone of the content beneath, faded smoothly to zero at bottom
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            renderEffect = blurEffect
                        }
                        .drawWithContent {
                            // Draw the GPU content layer at origin (clipped to header height only)
                            contentLayer?.let { drawLayer(it) }
                        },
                )
            }
        }

        // Layer 2: Soft wallpaper-top-color tint keeping status bar icons & title readable
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tintBrush),
        )
    }
}

/**
 * Helper drawing a host Box that records its children into a GPU [GraphicsLayer] so a sibling
 * [ProgressiveHeaderBackdrop] can blur only the top strip without re-rendering content on CPU.
 */
@Composable
fun BlurSourceContainer(
    graphicsLayer: GraphicsLayer,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (enabled) {
                    Modifier.drawWithContent {
                        graphicsLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(graphicsLayer)
                    }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.TopStart,
    ) {
        content()
    }
}
