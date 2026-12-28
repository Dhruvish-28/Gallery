package com.gallery.app.core.designsystem

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gallery.app.core.motion.GallerySprings
import com.gallery.app.core.motion.LocalReducedMotion
import kotlinx.coroutines.launch

/**
 * Optical frosted glass system inspired by the cool slate-teal (#1B405B)
 * to mint-ice (#DFF3EB) atmospheric glass design language.
 * Keeps crisp #163144 ink readability, hairline specular rims, and soft depth.
 */
object LiquidGlass {
    fun baseTint(isDark: Boolean, amberTinted: Boolean = false, strong: Boolean = false): Color {
        return when {
            amberTinted && isDark -> GalleryPalette.DarkAccentContainer.copy(alpha = if (strong) 0.92f else 0.72f)
            amberTinted && !isDark -> GalleryPalette.LightAccentContainer.copy(alpha = if (strong) 0.94f else 0.80f)
            isDark -> Color(0xFF152A3A).copy(alpha = if (strong) 0.82f else 0.56f)
            else -> Color.White.copy(alpha = if (strong) 0.86f else 0.62f)
        }
    }

    fun sheenBrush(isDark: Boolean, amberTinted: Boolean = false): Brush {
        return if (isDark) {
            if (amberTinted) {
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.24f),
                        GalleryPalette.DarkAtmosphereBottom.copy(alpha = 0.04f),
                        GalleryPalette.DarkAccent.copy(alpha = 0.14f),
                    ),
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFDFF3EB).copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.02f),
                        Color(0xFF1B405B).copy(alpha = 0.14f),
                    ),
                )
            }
        } else {
            if (amberTinted) {
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF234D6B).copy(alpha = 0.34f),
                        GalleryPalette.LightInk.copy(alpha = 0.06f),
                        Color(0xFF1B405B).copy(alpha = 0.20f),
                    ),
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.82f),
                        Color(0xFFDFF3EB).copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.48f),
                    ),
                )
            }
        }
    }

    fun specularBorderBrush(isDark: Boolean, amberTinted: Boolean = false): Brush {
        return if (isDark) {
            Brush.linearGradient(
                colors = listOf(
                    (if (amberTinted) Color.White else Color(0xFFDFF3EB)).copy(alpha = 0.46f),
                    Color.White.copy(alpha = 0.08f),
                    Color(0xFF79B8C9).copy(alpha = 0.24f),
                ),
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.96f),
                    (if (amberTinted) Color(0xFF163144) else Color(0xFFA9C5C2)).copy(alpha = 0.26f),
                    Color.White.copy(alpha = 0.78f),
                ),
            )
        }
    }

    fun editorialGlowBrush(isDark: Boolean, accent: Color): Brush {
        return if (isDark) {
            Brush.radialGradient(
                colors = listOf(
                    Color(0xFF295875).copy(alpha = 0.38f),
                    accent.copy(alpha = 0.14f),
                    Color.Transparent,
                ),
            )
        } else {
            Brush.radialGradient(
                colors = listOf(
                    Color(0xFFDFF3EB).copy(alpha = 0.85f),
                    Color(0xFFB5D2D4).copy(alpha = 0.25f),
                    Color.Transparent,
                ),
            )
        }
    }

    fun isDarkSurface(background: Color): Boolean {
        val luminance = 0.2126f * background.red + 0.7152f * background.green + 0.0722f * background.blue
        return luminance < 0.45f
    }
}

/**
 * Renders the serene slate-teal (#1B405B) to mint-ice (#DFF3EB) atmospheric backdrop.
 */
fun Modifier.synthexAtmosphereBackdrop(isDark: Boolean): Modifier = background(
    brush = if (isDark) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to GalleryPalette.DarkAtmosphereTop.copy(alpha = 0.92f),
                0.30f to GalleryPalette.DarkAtmosphereMid,
                1.0f to GalleryPalette.DarkAtmosphereBottom,
            ),
        )
    } else {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF9DBEC2),
                0.22f to Color(0xFFD5E9E5),
                0.55f to GalleryPalette.LightAtmosphereBottom,
                1.0f to Color(0xFFF3FAF8),
            ),
        )
    },
)

/**
 * Frosted glass container with hairline specular rim, soft diffused shadow,
 * and subtle diagonal sheen matching the slate-mint visual language.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    isDark: Boolean,
    amberTinted: Boolean = false,
    strong: Boolean = false,
    elevation: Dp = 10.dp,
    borderWidth: Dp = 1.dp,
    shadowAlpha: Float = if (isDark) 0.50f else 0.14f,
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        ambientColor = GalleryPalette.LightInk.copy(alpha = shadowAlpha),
        spotColor = GalleryPalette.LightInk.copy(alpha = shadowAlpha * 1.1f),
        clip = false,
    )
    .clip(shape)
    .background(LiquidGlass.baseTint(isDark = isDark, amberTinted = amberTinted, strong = strong), shape)
    .background(LiquidGlass.sheenBrush(isDark = isDark, amberTinted = amberTinted), shape)
    .drawWithCache {
        val topHighlight = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.18f else 0.68f),
                Color.Transparent,
            ),
            startY = 0f,
            endY = size.height * 0.40f,
        )
        val bottomCaustic = Brush.radialGradient(
            colors = listOf(
                Color(0xFFDFF3EB).copy(alpha = if (isDark) 0.10f else 0.34f),
                Color.Transparent,
            ),
            center = Offset(size.width * 0.80f, size.height * 0.96f),
            radius = (size.maxDimension * 0.56f).coerceAtLeast(1f),
        )
        onDrawWithContent {
            drawRect(brush = topHighlight)
            drawRect(brush = bottomCaustic)
            drawContent()
        }
    }
    .border(
        border = BorderStroke(borderWidth, LiquidGlass.specularBorderBrush(isDark = isDark, amberTinted = amberTinted)),
        shape = shape,
    )

/**
 * Spring-faded radial light bloom radiating from touch point.
 */
fun Modifier.liquidGlassTapGlow(
    glowColor: Color = Color.White,
): Modifier = composed {
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion) return@composed this

    val scope = rememberCoroutineScope()
    var tapPos by remember { mutableStateOf(Offset.Unspecified) }
    val glowAlpha = remember { Animatable(0f) }

    this
        .pointerInput(Unit) {
            detectTapGestures(
                onPress = { offset ->
                    tapPos = offset
                    scope.launch { glowAlpha.snapTo(0.26f) }
                    tryAwaitRelease()
                    scope.launch {
                        glowAlpha.animateTo(0f, GallerySprings.standard())
                    }
                },
            )
        }
        .drawWithContent {
            drawContent()
            if (glowAlpha.value > 0.01f && tapPos != Offset.Unspecified) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = glowAlpha.value),
                            Color.Transparent,
                        ),
                        center = tapPos,
                        radius = (size.maxDimension * 0.55f).coerceAtLeast(1f),
                    ),
                    radius = (size.maxDimension * 0.55f).coerceAtLeast(1f),
                    center = tapPos,
                )
            }
        }
}

/**
 * Forces dark slate frosted glass for media overlays (Viewer, video controls, details).
 */
fun Modifier.viewerGlass(
    shape: Shape,
    amberTinted: Boolean = false,
    elevation: Dp = 14.dp,
): Modifier = liquidGlass(
    shape = shape,
    isDark = true,
    amberTinted = amberTinted,
    strong = false,
    elevation = elevation,
    borderWidth = 1.dp,
    shadowAlpha = 0.58f,
)

/**
 * Hardware-accelerated backdrop blur on API 31+ (Android 12+).
 */
fun Modifier.liquidGlassBackdropBlur(radiusDp: Dp): Modifier = composed {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radiusDp > 0.dp) {
        val px = with(androidx.compose.ui.platform.LocalDensity.current) { radiusDp.toPx() }
        graphicsLayer {
            renderEffect = RenderEffect.createBlurEffect(
                px,
                px,
                Shader.TileMode.CLAMP,
            ).asComposeRenderEffect()
        }
    } else {
        this
    }
}

@Composable
fun rememberIsDarkTheme(): Boolean {
    val bg = MaterialTheme.colorScheme.background
    return LiquidGlass.isDarkSurface(bg) || isSystemInDarkTheme() && bg.red < 0.2f
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    amberTinted: Boolean = false,
    strong: Boolean = false,
    elevation: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    val isDark = rememberIsDarkTheme()
    Surface(
        modifier = modifier.liquidGlass(
            shape = shape,
            isDark = isDark,
            amberTinted = amberTinted,
            strong = strong,
            elevation = elevation,
        ),
        shape = shape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        content = content,
    )
}
