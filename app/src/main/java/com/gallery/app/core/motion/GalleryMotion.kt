package com.gallery.app.core.motion

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

val LocalReducedMotion = staticCompositionLocalOf { false }

private fun readReducedMotion(context: Context): Boolean {
    return try {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    } catch (_: Throwable) {
        false
    }
}

@Composable
fun ProvideReducedMotion(
    overrideReduced: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    var systemReduced by remember(context) { mutableStateOf(readReducedMotion(context)) }

    DisposableEffect(context) {
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                systemReduced = readReducedMotion(context)
            }
        }
        try {
            context.contentResolver.registerContentObserver(uri, false, observer)
        } catch (_: Throwable) {
        }
        onDispose {
            try {
                context.contentResolver.unregisterContentObserver(observer)
            } catch (_: Throwable) {
            }
        }
    }

    CompositionLocalProvider(
        LocalReducedMotion provides (systemReduced || overrideReduced),
        content = content,
    )
}

/**
 * Exact spring conversion from rust-glass `Tuning(response, damping)`
 * (crates/rust-glass/src/animation.rs):
 *   omega = 2*PI / response
 *   stiffness = omega * omega
 */
data class RustTuning(val response: Float, val damping: Float) {
    val stiffness: Float get() = ((2.0 * PI) / response.coerceAtLeast(0.01f)).let { (it * it).toFloat() }

    fun <T> spec(): SpringSpec<T> = spring(
        dampingRatio = damping.coerceIn(0.05f, 1f),
        stiffness = stiffness,
    )

    companion object {
        val SNAP = RustTuning(0.22f, 1.0f)
        val SMOOTH = RustTuning(0.38f, 0.86f)
        val PRESS = RustTuning(0.36f, 0.62f)
        val BOUNCY = RustTuning(0.48f, 0.68f)
        val APPEAR = RustTuning(0.44f, 0.70f)
        val LEAVE = RustTuning(0.28f, 1.0f)
        val TRAVEL = RustTuning(0.30f, 0.82f)
        val FOLLOW = RustTuning(0.13f, 0.90f)
        val TAB_SHRINK = RustTuning(0.20f, 1.0f)
        val TAB_NARROW = RustTuning(0.30f, 1.0f)
        val TAB_DROP = RustTuning(0.38f, 1.0f)
        val TAB_RISE = RustTuning(0.14f, 1.0f)
        val TAB_GROW = RustTuning(0.12f, 1.0f)
        val GLOW_ON = RustTuning(0.16f, 1.0f)
        val GLOW_OFF = RustTuning(0.34f, 0.90f)
        val PRESS_IN = RustTuning(0.24f, 0.78f)
        val PRESS_OUT = RustTuning(0.40f, 0.80f)
    }
}

/**
 * Shared spring presets mapped straight to rust-glass `Tuning`.
 */
object GallerySprings {
    fun <T> sharedBounds(): SpringSpec<T> = RustTuning.SMOOTH.spec()
    fun <T> dismissSettle(): SpringSpec<T> = RustTuning.TRAVEL.spec()
    fun <T> pinchReflow(): SpringSpec<T> = RustTuning.SMOOTH.spec()
    fun <T> dockIndicator(): SpringSpec<T> = RustTuning.TRAVEL.spec()
    fun <T> dockVisibility(): SpringSpec<T> = RustTuning.TAB_SHRINK.spec()
    fun <T> pressScale(): SpringSpec<T> = RustTuning.PRESS_IN.spec()
    fun <T> selectionScale(): SpringSpec<T> = RustTuning.TRAVEL.spec()
    fun <T> checkmarkPop(): SpringSpec<T> = RustTuning.BOUNCY.spec()
    fun <T> standard(): SpringSpec<T> = RustTuning.SNAP.spec()
    fun <T> appear(): SpringSpec<T> = RustTuning.APPEAR.spec()
    fun <T> leave(): SpringSpec<T> = RustTuning.LEAVE.spec()

    fun <T> resolve(reducedMotion: Boolean, spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spec
}

/**
 * Exact rubber-band function from rust-glass `widgets/press.rs`.
 */
fun rubberBand(distance: Float, limit: Float): Float {
    val a = abs(distance) * 0.55f
    return sign(distance) * (1f - 1f / (a / limit.coerceAtLeast(0.001f) + 1f)) * limit
}

/**
 * Exact closed-form damped harmonic spring from rust-glass `Spring::step` (src/animation.rs).
 * Used for `LiquidFlow` menus and velocity-stretching slider/toggle thumbs.
 */
class DampedSpring(var value: Float = 0f, var velocity: Float = 0f, private var started: Boolean = true) {
    fun step(target: Float, tuning: RustTuning, dt: Float, precision: Float = 0.002f): Boolean {
        if (!started) {
            value = target
            velocity = 0f
            started = true
            return false
        }
        if (value == target && velocity == 0f) return false
        val w = (2.0 * PI / tuning.response.coerceAtLeast(0.01f)).toFloat()
        val z = tuning.damping.coerceIn(0.05f, 1f)
        val x0 = value - target
        val v0 = velocity
        val safeDt = dt.coerceIn(0f, 0.1f)
        val x: Float
        val v: Float
        val reach: Float
        if (z > 0.999f) {
            val c = v0 + w * x0
            val e = exp(-w * safeDt)
            x = (x0 + c * safeDt) * e
            v = (v0 - w * c * safeDt) * e
            reach = abs(x) + abs(v + w * x) / (Math.E.toFloat() * w)
        } else {
            val wd = w * sqrt(1f - z * z)
            val e = exp(-z * w * safeDt)
            val s = sin(wd * safeDt)
            val c = kotlin.math.cos(wd * safeDt)
            val b = (v0 + z * w * x0) / wd
            x = e * (x0 * c + b * s)
            v = e * (v0 * c - (z * w * b + wd * x0) * s)
            val envTerm = (v + z * w * x) / wd
            reach = sqrt(x * x + envTerm * envTerm)
        }
        value = target + x
        velocity = v
        if (reach < precision) {
            value = target
            velocity = 0f
            return false
        }
        return true
    }

    fun set(v: Float) {
        value = v
        velocity = 0f
        started = true
    }
}

/**
 * Exact `Flow` presets from rust-glass `src/animation.rs`.
 */
@Immutable
data class LiquidFlow(
    val stretch: RustTuning,
    val volume: RustTuning,
    val drain: Float,
    val kick: Float,
) {
    companion object {
        val GROW = LiquidFlow(RustTuning(0.355f, 0.81f), RustTuning(0.22f, 0.71f), drain = 0f, kick = 6.8f)
        val SHRINK = LiquidFlow(RustTuning(0.42f, 0.83f), RustTuning(0.20f, 0.63f), drain = 0.26f, kick = 0f)
        val PINCH = LiquidFlow(RustTuning(0.06f, 1.0f), RustTuning(0.06f, 1.0f), drain = 0f, kick = 0f)
    }
}

/**
 * Exact port of rust-glass `Liquid` (menus pinch into a drop, swell round,
 * stretch into menu, and bulge while draining back into the button).
 */
class LiquidRect(initial: Rect) {
    private var pivotX = DampedSpring(initial.center.x)
    private var pivotY = DampedSpring(initial.center.y)
    private var holdX = 0.5f
    private var holdY = 0.5f
    private var major = DampedSpring(initial.width.coerceAtLeast(1f))
    private var axisX = true
    private var volume = DampedSpring(initial.width.coerceAtLeast(1f) * initial.height.coerceAtLeast(1f))
    private var drain = DampedSpring(volume.value)
    private var target = initial
    private var spread = initial.height.coerceAtLeast(1f) * 1.3f
    private var round = Float.MAX_VALUE
    private var shrinking = false

    fun current(): Rect {
        val m = major.value.coerceAtLeast(1f)
        val n = (volume.value / m).coerceAtLeast(1f)
        val w = if (axisX) m else n
        val h = if (axisX) n else m
        return Rect(
            left = pivotX.value - holdX * w,
            top = pivotY.value - holdY * h,
            right = pivotX.value - holdX * w + w,
            bottom = pivotY.value - holdY * h + h,
        )
    }

    fun step(nextTarget: Rect, dt: Float, grow: LiquidFlow = LiquidFlow.GROW, shrink: LiquidFlow = LiquidFlow.SHRINK): Boolean {
        val cur = current()
        val moved = max(abs(nextTarget.left - target.left), abs(nextTarget.top - target.top)) +
            max(abs(nextTarget.right - target.right), abs(nextTarget.bottom - target.bottom))
        val toW = nextTarget.width.coerceAtLeast(1f)
        val toH = nextTarget.height.coerceAtLeast(1f)
        if (moved > 0.01f) {
            holdX = if (abs(toW - cur.width) > 0.5f) ((cur.left - nextTarget.left) / (toW - cur.width)).coerceIn(0f, 1f) else 0.5f
            holdY = if (abs(toH - cur.height) > 0.5f) ((cur.top - nextTarget.top) / (toH - cur.height)).coerceIn(0f, 1f) else 0.5f
            val dx = abs(kotlin.math.ln(toW / cur.width.coerceAtLeast(1f)))
            val dy = abs(kotlin.math.ln(toH / cur.height.coerceAtLeast(1f)))
            if (abs(dx - dy) > 0.001f) axisX = dx >= dy
            pivotX.set(cur.left + holdX * cur.width)
            pivotY.set(cur.top + holdY * cur.height)
            major.set(if (axisX) cur.width else cur.height)
            val area = cur.width * cur.height
            volume.set(area)
            val otherCur = if (axisX) cur.height else cur.width
            val otherTo = if (axisX) toH else toW
            spread = max(otherCur, otherTo) * 1.3f
            val majorCur = if (axisX) cur.width else cur.height
            val majorTo = if (axisX) toW else toH
            round = max(1f, max(otherCur / majorCur.coerceAtLeast(1f), otherTo / majorTo.coerceAtLeast(1f)))
            val isShrink = toW * toH < area - 0.5f
            if (isShrink && !shrinking) drain.set(area)
            shrinking = isShrink
            target = nextTarget
            val f = if (shrinking) shrink else grow
            if (f.kick != 0f) {
                major.velocity += f.kick * ((if (axisX) toW else toH) - major.value)
            }
        }
        val flow = if (shrinking) shrink else grow
        val targetPivotX = nextTarget.left + holdX * toW
        val targetPivotY = nextTarget.top + holdY * toH
        var moving = pivotX.step(targetPivotX, flow.stretch, dt, 0.05f)
        moving = pivotY.step(targetPivotY, flow.stretch, dt, 0.05f) || moving
        moving = major.step(if (axisX) toW else toH, flow.stretch, dt, 0.05f) || moving
        val targetArea = toW * toH
        val fine = 0.05f * max(toW, toH)
        val fill = if (shrinking && flow.drain > 0f) {
            moving = drain.step(targetArea, RustTuning(flow.drain, 1f), dt, fine) || moving
            drain.value
        } else {
            targetArea
        }
        moving = volume.step(fill, flow.volume, dt, fine) || moving
        val m = major.value.coerceAtLeast(1f)
        val cap = min(m * round, spread) * m
        if (volume.value > cap) {
            volume.value = cap
            volume.velocity = min(volume.velocity, 0f)
        }
        return moving
    }
}

/**
 * Presses swell outward slightly (rust-glass `PressEffect`: min(h*0.16, 7dp))
 * with directional rubber-band feedback, never shrinking text awkwardly.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.galleryPressScale(
    enabled: Boolean = true,
    pressedScale: Float = 1.045f,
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
        animationSpec = GallerySprings.resolve(
            reducedMotion,
            if (isPressed) RustTuning.PRESS_IN.spec() else RustTuning.PRESS_OUT.spec(),
        ),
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

fun Modifier.galleryScaleFeedback(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 1.04f,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) pressedScale else 1f,
        animationSpec = GallerySprings.resolve(
            reducedMotion,
            if (isPressed) RustTuning.PRESS_IN.spec() else RustTuning.PRESS_OUT.spec(),
        ),
        label = "scale_feedback",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Tracks pointer press origin and fades radial touch glow using exact
 * rust-glass `glow_tuning` (0.16s rise, 0.34s fall).
 */
@Composable
fun rememberPressGlowState(): PressGlowState {
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    return remember(reducedMotion) { PressGlowState(scope, reducedMotion) }
}

class PressGlowState(
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val reducedMotion: Boolean,
) {
    var position by mutableStateOf(Offset.Unspecified)
    val strength = Animatable(0f)

    fun onPressDown(offset: Offset) {
        if (reducedMotion) return
        position = offset
        scope.launch { strength.animateTo(1f, RustTuning.GLOW_ON.spec()) }
    }

    fun onPressUp() {
        if (reducedMotion) return
        scope.launch { strength.animateTo(0f, RustTuning.GLOW_OFF.spec()) }
    }
}

fun Modifier.trackPressGlow(state: PressGlowState): Modifier = pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        state.onPressDown(down.position)
        try {
            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val pressed = event.changes.firstOrNull { it.pressed } ?: break
                state.position = pressed.position
            }
        } finally {
            state.onPressUp()
        }
    }
}
