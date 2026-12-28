package com.gallery.app.core.motion

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback

val LocalReducedMotion = staticCompositionLocalOf { false }

private fun readReducedMotion(context: Context): Boolean {
    return try {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        scale == 0f
    } catch (_: Throwable) {
        false
    }
}

@Composable
fun ProvideReducedMotion(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var reduced by remember(context) { mutableStateOf(readReducedMotion(context)) }

    DisposableEffect(context) {
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = readReducedMotion(context)
            }
        }
        try {
            context.contentResolver.registerContentObserver(uri, false, observer)
        } catch (_: Throwable) {
            // Best-effort observer; initial value already read.
        }
        onDispose {
            try {
                context.contentResolver.unregisterContentObserver(observer)
            } catch (_: Throwable) {
            }
        }
    }

    CompositionLocalProvider(LocalReducedMotion provides reduced, content = content)
}

/**
 * Shared physics-based spring presets used throughout Gallery.
 * Gesture-driven animations never use fixed-duration tweens.
 */
object GallerySprings {
    fun <T> sharedBounds(): SpringSpec<T> = spring(
        dampingRatio = 0.84f,
        stiffness = 420f,
    )

    fun <T> dismissSettle(): SpringSpec<T> = spring(
        dampingRatio = 0.82f,
        stiffness = 460f,
    )

    fun <T> pinchReflow(): SpringSpec<T> = spring(
        dampingRatio = 0.86f,
        stiffness = 380f,
    )

    fun <T> dockIndicator(): SpringSpec<T> = spring(
        dampingRatio = 0.72f,
        stiffness = 360f,
    )

    fun <T> dockVisibility(): SpringSpec<T> = spring(
        dampingRatio = 0.82f,
        stiffness = 420f,
    )

    fun <T> pressScale(): SpringSpec<T> = spring(
        dampingRatio = 0.68f,
        stiffness = 550f,
    )

    fun <T> selectionScale(): SpringSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = 480f,
    )

    fun <T> checkmarkPop(): SpringSpec<T> = spring(
        dampingRatio = 0.58f,
        stiffness = 500f,
    )

    fun <T> standard(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    fun <T> resolve(reducedMotion: Boolean, spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spec
}

/**
 * Scales interactive controls to 0.94 on press with a spring and light haptic feedback.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.galleryPressScale(
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    withHaptics: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reducedMotion) pressedScale else 1f,
        animationSpec = GallerySprings.resolve(reducedMotion, GallerySprings.pressScale()),
        label = "press_scale",
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .combinedClickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onLongClick = onLongClick?.let { longAction ->
                {
                    if (withHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    longAction()
                }
            },
            onClick = {
                if (withHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        )
}

/**
 * Visual-only press scale modifier for use with standard IconButton / Surface clicks.
 */
fun Modifier.galleryScaleFeedback(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.94f,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) pressedScale else 1f,
        animationSpec = GallerySprings.resolve(reducedMotion, GallerySprings.pressScale()),
        label = "scale_feedback",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
