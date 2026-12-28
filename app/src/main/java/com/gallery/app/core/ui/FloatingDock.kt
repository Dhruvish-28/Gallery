package com.gallery.app.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gallery.app.core.designsystem.CapsuleSquircle
import com.gallery.app.core.designsystem.GalleryPalette
import com.gallery.app.core.designsystem.GlassMaterial
import com.gallery.app.core.designsystem.LocalIsDarkTheme
import com.gallery.app.core.designsystem.LocalRustGlassSettings
import com.gallery.app.core.designsystem.RustGlassSurface
import com.gallery.app.core.designsystem.rustGlass
import com.gallery.app.core.icons.GalleryIcons
import com.gallery.app.core.motion.GallerySprings
import com.gallery.app.core.motion.LocalReducedMotion
import com.gallery.app.core.motion.RustTuning
import com.gallery.app.core.motion.galleryScaleFeedback
import com.gallery.app.core.motion.rememberPressGlowState
import com.gallery.app.core.motion.trackPressGlow
import com.gallery.app.domain.model.GalleryDestination
import kotlin.math.abs

/**
 * Exact rust-glass `TabBar` (widgets/tab_bar.rs & preview/segments.jpg):
 * - Floating `REGULAR` glass capsule (`62dp` tall)
 * - Draggable selection lifts into a clear `BLOB` lens with velocity stretch
 * - Resting selection pill uses exact `PILL = (0.083, 0.50)` shade
 * - Detached `62dp` circular Search button (`CIRCLE_GAP = 14dp`)
 * - Minimizes cleanly into a `48dp` round button with the active tab icon on scroll down
 */
@Composable
fun FloatingDock(
    selected: GalleryDestination,
    visible: Boolean,
    onSelect: (GalleryDestination) -> Unit,
    onSearchClick: (() -> Unit)? = null,
    pagerPositionProvider: (() -> Float)? = null,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    val settings = LocalRustGlassSettings.current
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val surface = RustGlassSurface.glass(if (isDark) 1f else 0f)

    val destinations = remember {
        listOf(
            DockTab(GalleryDestination.TIMELINE, GalleryIcons.Timeline),
            DockTab(GalleryDestination.COLLECTIONS, GalleryIcons.Collections),
            DockTab(GalleryDestination.STUDIO, GalleryIcons.Studio),
        )
    }

    val selectedIndex = destinations.indexOfFirst { it.destination == selected }.coerceAtLeast(0)
    val barHeight by animateDpAsState(
        targetValue = if (visible) 62.dp else 48.dp,
        animationSpec = GallerySprings.resolve(reducedMotion, if (visible) RustTuning.TAB_GROW.spec() else RustTuning.TAB_SHRINK.spec()),
        label = "tab_bar_h",
    )
    val barWidth by animateDpAsState(
        targetValue = if (visible) 264.dp else 48.dp,
        animationSpec = GallerySprings.resolve(reducedMotion, if (visible) RustTuning.TAB_GROW.spec() else RustTuning.TAB_SHRINK.spec()),
        label = "tab_bar_w",
    )
    val labelsAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = GallerySprings.resolve(reducedMotion, RustTuning.SNAP.spec()),
        label = "tab_labels_alpha",
    )

    // Draggable blob state
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var dragVelocity by remember { mutableFloatStateOf(0f) }

    val glowState = rememberPressGlowState()
    val searchGlow = rememberPressGlowState()

    val targetFraction = if (isDragging) dragFraction else selectedIndex.toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = GallerySprings.resolve(
            reducedMotion,
            if (isDragging) RustTuning.FOLLOW.spec() else RustTuning.TRAVEL.spec(),
        ),
        label = "tab_blob_pos",
    )
    val blobLift by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = GallerySprings.resolve(reducedMotion, RustTuning.PRESS.spec()),
        label = "tab_blob_lift",
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (visible) 14.dp else 10.dp),
    ) {
        // Main TabBar capsule (or minimized circular active-tab button)
        Box(
            modifier = Modifier
                .width(barWidth)
                .height(barHeight)
                .trackPressGlow(glowState)
                .rustGlass(
                    shape = CapsuleSquircle,
                    material = GlassMaterial.REGULAR,
                    isDark = isDark,
                    pressGlow = glowState,
                    elevationOverride = 12.dp,
                )
                .then(
                    if (!visible) {
                        Modifier.clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(selected)
                        }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (!visible && labelsAlpha < 0.1f) {
                Icon(
                    imageVector = destinations[selectedIndex].icon,
                    contentDescription = selected.label,
                    tint = settings.accent,
                    modifier = Modifier.size(23.dp),
                )
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                        .graphicsLayer { alpha = labelsAlpha }
                        .pointerInput(destinations.size) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    isDragging = true
                                    val slotPx = (size.width / destinations.size.toFloat()).coerceAtLeast(1f)
                                    dragFraction = ((offset.x / slotPx) - 0.5f).coerceIn(0f, destinations.lastIndex.toFloat())
                                },
                                onDragEnd = {
                                    val chosen = dragFraction.toInt().coerceIn(0, destinations.lastIndex)
                                    val rounded = kotlin.math.round(dragFraction).toInt().coerceIn(0, destinations.lastIndex)
                                    isDragging = false
                                    dragVelocity = 0f
                                    if (rounded != selectedIndex || chosen != selectedIndex) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelect(destinations[rounded].destination)
                                    }
                                },
                                onDragCancel = {
                                    isDragging = false
                                    dragVelocity = 0f
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragVelocity = dragAmount * 14f
                                    val slotPx = (size.width / destinations.size.toFloat()).coerceAtLeast(1f)
                                    dragFraction = ((change.position.x / slotPx) - 0.5f)
                                        .coerceIn(-0.1f, destinations.lastIndex + 0.1f)
                                },
                            )
                        },
                ) {
                    val slotW = maxWidth / destinations.size
                    val stretchX = 1f + blobLift * 0.12f + (abs(dragVelocity) * 0.0012f).coerceAtMost(0.14f)
                    val stretchY = 1f + blobLift * 0.18f - (abs(dragVelocity) * 0.0006f).coerceAtMost(0.06f)

                    // Resting pill shade (`PILL = (0.083, 0.50)`) or lifted clear `BLOB` lens
                    val pillColor = if (isDark) {
                        Color.White.copy(alpha = 0.13f)
                    } else {
                        Color.Black.copy(alpha = 0.065f)
                    }

                    Box(
                        modifier = Modifier
                            .offset {
                                val slotPx = (constraints.maxWidth - 0) / destinations.size.toFloat()
                                val livePos = if (!isDragging && pagerPositionProvider != null) {
                                    pagerPositionProvider().coerceIn(0f, destinations.lastIndex.toFloat())
                                } else {
                                    animatedFraction.coerceIn(0f, destinations.lastIndex.toFloat())
                                }
                                androidx.compose.ui.unit.IntOffset(
                                    x = (slotPx * livePos).toInt(),
                                    y = 0,
                                )
                            }
                            .width(slotW)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = stretchX
                                scaleY = stretchY
                            }
                            .then(
                                if (blobLift > 0.2f) {
                                    Modifier.rustGlass(
                                        shape = CapsuleSquircle,
                                        material = GlassMaterial.BLOB,
                                        isDark = isDark,
                                        elevationOverride = 8.dp,
                                    )
                                } else {
                                    Modifier
                                        .clip(CapsuleSquircle)
                                        .background(pillColor)
                                }
                            ),
                    )

                    Row(modifier = Modifier.fillMaxSize()) {
                        destinations.forEachIndexed { idx, tab ->
                            val isSelected = idx == selectedIndex
                            val activeTint = if (isDark && settings.accent == GalleryPalette.Blue) {
                                Color(0xFF3399FF)
                            } else {
                                settings.accent
                            }
                            val tint by animateColorAsState(
                                targetValue = if (isSelected) activeTint else surface.textColor.copy(alpha = if (isDark) 0.92f else 0.86f),
                                animationSpec = GallerySprings.resolve(reducedMotion, RustTuning.SNAP.spec()),
                                label = "tab_tint",
                            )
                            val interactionSource = remember { MutableInteractionSource() }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(CapsuleSquircle)
                                    .galleryScaleFeedback(interactionSource = interactionSource, pressedScale = 1.04f)
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelect(tab.destination)
                                        },
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.destination.label,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = tab.destination.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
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

        // Detached circular Search button (exact match to `TabBar::search` in preview/segments.jpg)
        if (onSearchClick != null) {
            val searchSize by animateDpAsState(
                targetValue = if (visible) 62.dp else 48.dp,
                animationSpec = GallerySprings.resolve(reducedMotion, if (visible) RustTuning.TAB_GROW.spec() else RustTuning.TAB_SHRINK.spec()),
                label = "search_circle_size",
            )
            val searchInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(searchSize)
                    .galleryScaleFeedback(interactionSource = searchInteraction, pressedScale = 1.09f) // SWELL = 0.09
                    .trackPressGlow(searchGlow)
                    .rustGlass(
                        shape = CircleShape,
                        material = GlassMaterial.REGULAR,
                        isDark = isDark,
                        pressGlow = searchGlow,
                        elevationOverride = 12.dp,
                    )
                    .clickable(
                        interactionSource = searchInteraction,
                        indication = null,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSearchClick()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = GalleryIcons.Search,
                    contentDescription = "Search",
                    tint = surface.textColor,
                    modifier = Modifier.size(if (visible) 24.dp else 20.dp),
                )
            }
        }
    }
}

private data class DockTab(
    val destination: GalleryDestination,
    val icon: ImageVector,
)
