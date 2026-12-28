package com.gallery.app.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.gallery.app.core.designsystem.liquidGlass
import com.gallery.app.core.designsystem.rememberIsDarkTheme
import com.gallery.app.core.motion.GallerySprings
import com.gallery.app.core.motion.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Right-edge liquid-glass fast scrollbar designed for 10,000+ item timelines.
 * Shows a floating amber-tinted liquid-glass date pill while scrubbing.
 */
@Composable
fun FastScrollbar(
    scrollFraction: Float,
    isScrolling: Boolean,
    totalItems: Int,
    pillLabelProvider: (Float) -> String,
    onScrubToFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (totalItems < 24) return

    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isDark = rememberIsDarkTheme()

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(scrollFraction) }
    var keepVisible by remember { mutableStateOf(false) }
    var lastPillLabel by remember { mutableStateOf("") }

    LaunchedEffect(isScrolling, isDragging) {
        if (isScrolling || isDragging) {
            keepVisible = true
        } else {
            delay(1100L)
            keepVisible = false
        }
    }

    val effectiveFraction = (if (isDragging) dragFraction else scrollFraction).coerceIn(0f, 1f)
    val thumbAlpha by animateFloatAsState(
        targetValue = if (keepVisible) 1f else 0f,
        animationSpec = GallerySprings.resolve(reducedMotion, GallerySprings.standard()),
        label = "scrollbar_alpha",
    )
    val pillScale by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0.85f,
        animationSpec = GallerySprings.resolve(reducedMotion, GallerySprings.checkmarkPop()),
        label = "scrollbar_pill_scale",
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = GallerySprings.resolve(reducedMotion, GallerySprings.standard()),
        label = "scrollbar_pill_alpha",
    )

    val thumbHeightDp = 46.dp
    val thumbHeightPx = with(density) { thumbHeightDp.toPx() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .width(36.dp)
            .padding(vertical = 8.dp),
    ) {
        val trackHeightPx = (constraints.maxHeight.toFloat() - thumbHeightPx).coerceAtLeast(1f)
        val thumbOffsetY = (effectiveFraction * trackHeightPx).roundToInt()

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(36.dp)
                .align(Alignment.CenterEnd)
                .pointerInput(totalItems, trackHeightPx) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val f = ((offset.y - thumbHeightPx / 2f) / trackHeightPx).coerceIn(0f, 1f)
                            dragFraction = f
                            lastPillLabel = pillLabelProvider(f)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onScrubToFraction(f)
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val f = ((change.position.y - thumbHeightPx / 2f) / trackHeightPx).coerceIn(0f, 1f)
                            dragFraction = f
                            val newLabel = pillLabelProvider(f)
                            if (newLabel != lastPillLabel) {
                                lastPillLabel = newLabel
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onScrubToFraction(f)
                        },
                    )
                },
        ) {
            val currentLabel = pillLabelProvider(effectiveFraction)
            if (currentLabel.isNotBlank() && pillAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset {
                            IntOffset(
                                x = with(density) { (-44.dp).roundToPx() },
                                y = thumbOffsetY + with(density) { 4.dp.roundToPx() },
                            )
                        }
                        .graphicsLayer {
                            alpha = pillAlpha
                            scaleX = pillScale
                            scaleY = pillScale
                        }
                        .liquidGlass(
                            shape = RoundedCornerShape(16.dp),
                            isDark = isDark,
                            amberTinted = true,
                            strong = true,
                            elevation = 8.dp,
                        ),
                ) {
                    Text(
                        text = currentLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 5.dp)
                    .offset { IntOffset(0, thumbOffsetY) }
                    .width(if (isDragging) 24.dp else 18.dp)
                    .height(thumbHeightDp)
                    .graphicsLayer { alpha = thumbAlpha }
                    .liquidGlass(
                        shape = CircleShape,
                        isDark = isDark,
                        amberTinted = isDragging,
                        strong = true,
                        elevation = 6.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(16.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDragging) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                            },
                        ),
                )
            }
        }
    }
}
