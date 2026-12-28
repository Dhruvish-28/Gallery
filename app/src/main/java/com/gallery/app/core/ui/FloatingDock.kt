package com.gallery.app.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gallery.app.core.designsystem.liquidGlass
import com.gallery.app.core.designsystem.liquidGlassTapGlow
import com.gallery.app.core.designsystem.rememberIsDarkTheme
import com.gallery.app.core.icons.GalleryIcons
import com.gallery.app.core.motion.GallerySprings
import com.gallery.app.core.motion.LocalReducedMotion
import com.gallery.app.core.motion.galleryScaleFeedback
import com.gallery.app.domain.model.GalleryDestination

/**
 * Slim sculpted liquid-glass floating pill dock with a spring-driven sliding amber highlight.
 * Shrinks and tucks downward on scroll down, returns smoothly on scroll up.
 */
@Composable
fun FloatingDock(
    selected: GalleryDestination,
    visible: Boolean,
    onSelect: (GalleryDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val isDark = rememberIsDarkTheme()
    val destinations = remember {
        listOf(
            DockTab(GalleryDestination.TIMELINE, GalleryIcons.Timeline),
            DockTab(GalleryDestination.COLLECTIONS, GalleryIcons.Collections),
            DockTab(GalleryDestination.STUDIO, GalleryIcons.Studio),
        )
    }

    val visibilityScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.78f,
        animationSpec = GallerySprings.resolve(reducedMotion, GallerySprings.dockVisibility()),
        label = "dock_scale",
    )
    val visibilityAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = GallerySprings.resolve(reducedMotion, GallerySprings.dockVisibility()),
        label = "dock_alpha",
    )
    val translationYFraction by animateFloatAsState(
        targetValue = if (visible) 0f else 1f,
        animationSpec = GallerySprings.resolve(reducedMotion, GallerySprings.dockVisibility()),
        label = "dock_translate",
    )

    val selectedIndex = destinations.indexOfFirst { it.destination == selected }.coerceAtLeast(0)

    Box(
        modifier = modifier
            .height(62.dp)
            .width(322.dp)
            .graphicsLayer {
                scaleX = visibilityScale
                scaleY = visibilityScale
                alpha = visibilityAlpha
                translationY = translationYFraction * 82f
            }
            .liquidGlass(
                shape = CircleShape,
                isDark = isDark,
                amberTinted = false,
                strong = false,
                elevation = 18.dp,
                borderWidth = 1.dp,
            )
            .liquidGlassTapGlow(
                glowColor = MaterialTheme.colorScheme.primary,
            ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp),
        ) {
            val slotWidth = maxWidth / destinations.size
            // Liquid amber sliding capsule highlight with subtle spring overshoot + squash stretch
            val indicatorTarget = slotWidth * selectedIndex
            val indicatorOffset by animateDpAsState(
                targetValue = indicatorTarget,
                animationSpec = GallerySprings.resolve(reducedMotion, GallerySprings.dockIndicator()),
                label = "dock_indicator_offset",
            )
            val travelFraction = if (slotWidth.value > 0f) {
                (kotlin.math.abs((indicatorOffset - indicatorTarget).value) / slotWidth.value).coerceIn(0f, 1f)
            } else {
                0f
            }

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = 1f + travelFraction * 0.08f
                        scaleY = 1f - travelFraction * 0.06f
                    }
                    .liquidGlass(
                        shape = CircleShape,
                        isDark = isDark,
                        amberTinted = true,
                        strong = true,
                        elevation = 6.dp,
                        borderWidth = 0.9.dp,
                        shadowAlpha = if (isDark) 0.42f else 0.16f,
                    ),
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                destinations.forEach { tab ->
                    val isSelected = tab.destination == selected
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = GallerySprings.resolve(reducedMotion, GallerySprings.standard()),
                        label = "dock_tint",
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .galleryScaleFeedback(interactionSource = interactionSource, pressedScale = 0.94f)
                            .clickable(
                                enabled = visible,
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(tab.destination)
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.destination.label,
                                tint = tint,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = tab.destination.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class DockTab(
    val destination: GalleryDestination,
    val icon: ImageVector,
)
