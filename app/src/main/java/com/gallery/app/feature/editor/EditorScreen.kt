package com.gallery.app.feature.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Shader
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Size as CoilSize
import com.gallery.app.core.designsystem.GalleryPalette
import com.gallery.app.core.designsystem.LocalSurface
import com.gallery.app.core.designsystem.RustGlassSurface
import com.gallery.app.core.designsystem.viewerGlass
import com.gallery.app.core.icons.GalleryIcons
import com.gallery.app.core.ui.RustGlassSegmented
import com.gallery.app.core.ui.RustGlassSlider
import com.gallery.app.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class EditorTab(val label: String, val icon: ImageVector) {
    CROP("Crop", GalleryIcons.Crop),
    ADJUST("Adjust", GalleryIcons.Tune),
    FILTER("Filters", GalleryIcons.Filter),
    BLUR("Blur", GalleryIcons.Edit),
}

private enum class AdjustField(val label: String, val range: ClosedFloatingPointRange<Float>) {
    BRIGHTNESS("Brightness", -1f..1f),
    CONTRAST("Contrast", -1f..1f),
    SATURATION("Saturation", -1f..1f),
    WARMTH("Warmth", -1f..1f),
    VIGNETTE("Vignette", 0f..1f),
}

@Composable
fun EditorScreen(
    item: MediaItem,
    onClose: () -> Unit,
    onSavedCopy: (Uri) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var state by remember(item.id) { mutableStateOf(EditState()) }
    val undoStack = remember(item.id) { mutableStateListOf<EditState>() }
    val redoStack = remember(item.id) { mutableStateListOf<EditState>() }
    var activeTab by remember { mutableStateOf(EditorTab.CROP) }
    var activeAdjust by remember { mutableStateOf(AdjustField.BRIGHTNESS) }
    var showOriginal by remember { mutableStateOf(false) }
    var activeBlurKind by remember { mutableStateOf(BlurKind.GAUSSIAN) }
    var blurStrength by remember { mutableStateOf(0.65f) }
    var blurBrushRadius by remember { mutableStateOf(0.07f) }
    var activeBlurPoints by remember { mutableStateOf<List<BlurPoint>>(emptyList()) }
    var blurBaseBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }

    androidx.compose.runtime.LaunchedEffect(item.id, activeTab, state.blurStrokes.isNotEmpty()) {
        if (blurBaseBitmap == null && (activeTab == EditorTab.BLUR || state.blurStrokes.isNotEmpty())) {
            blurBaseBitmap = withContext(Dispatchers.IO) {
                try {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(Uri.parse(item.contentUri))?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                    val maxDim = maxOf(opts.outWidth, opts.outHeight).coerceAtLeast(1)
                    var sample = 1
                    while (maxDim / sample > 720) sample *= 2
                    val decOpts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    context.contentResolver.openInputStream(Uri.parse(item.contentUri))?.use {
                        BitmapFactory.decodeStream(it, null, decOpts)
                    }
                } catch (_: Throwable) {
                    null
                }
            }
        }
    }
    var showExportSheet by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }

    fun pushEdit(next: EditState) {
        if (next == state) return
        undoStack.add(state)
        if (undoStack.size > 30) undoStack.removeAt(0)
        redoStack.clear()
        state = next
    }

    BackHandler(enabled = !isSaving) { onClose() }

    // Only rebuild ColorMatrix when color/filter values change — never on crop or rotation drags!
    val colorMatrix = remember(
        showOriginal,
        state.brightness,
        state.contrast,
        state.saturation,
        state.warmth,
        state.vignette,
        state.filter,
        state.filterIntensity,
    ) {
        if (showOriginal) ColorMatrix() else ColorMatrix(EditorEngine.buildColorMatrixValues(state))
    }

    // Downscaled GPU-friendly preview request decoded off the main thread (never 12–50MP original!)
    val previewRequest = remember(item.id, item.contentUri) {
        ImageRequest.Builder(context)
            .data(item.contentUri)
            .size(CoilSize(1280, 1280))
            .precision(Precision.INEXACT)
            .allowHardware(true)
            .crossfade(false)
            .memoryCacheKey("editor_preview_${item.id}")
            .build()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E10))
            .displayCutoutPadding(),
    ) {
        // Top liquid-glass header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .viewerGlass(CircleShape)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorIconBtn(GalleryIcons.Close, "Close") { onClose() }
                EditorIconBtn(
                    GalleryIcons.Undo,
                    "Undo",
                    tint = if (undoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f),
                ) {
                    if (undoStack.isNotEmpty()) {
                        redoStack.add(state)
                        state = undoStack.removeAt(undoStack.lastIndex)
                    }
                }
                EditorIconBtn(
                    GalleryIcons.Redo,
                    "Redo",
                    tint = if (redoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f),
                ) {
                    if (redoStack.isNotEmpty()) {
                        undoStack.add(state)
                        state = redoStack.removeAt(redoStack.lastIndex)
                    }
                }
            }

            Button(
                onClick = { showExportSheet = true },
                enabled = !isSaving,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GalleryPalette.DarkAccent,
                    contentColor = GalleryPalette.DarkOnAccent,
                ),
            ) {
                Icon(GalleryIcons.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save copy", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Live preview canvas + crop overlay (clipToBounds prevents rotated images bleeding over bars!)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clipToBounds()
                .onSizeChanged { previewSize = it }
                .then(
                    if (activeTab == EditorTab.BLUR) {
                        Modifier.pointerInput(activeBlurKind, blurStrength, blurBrushRadius, previewSize, state.rotationQuarterTurns) {
                            val w = previewSize.width.toFloat().coerceAtLeast(1f)
                            val h = previewSize.height.toFloat().coerceAtLeast(1f)
                            val orientedSwap = state.rotationQuarterTurns % 2 != 0
                            val imgW = (if (orientedSwap) item.height else item.width).coerceAtLeast(1).toFloat()
                            val imgH = (if (orientedSwap) item.width else item.height).coerceAtLeast(1).toFloat()
                            val fitScale = minOf(w / imgW, h / imgH)
                            val dispW = imgW * fitScale
                            val dispH = imgH * fitScale
                            val left = (w - dispW) * 0.5f
                            val top = (h - dispH) * 0.5f

                            fun toNorm(pos: Offset): BlurPoint? {
                                if (pos.x < left || pos.x > left + dispW || pos.y < top || pos.y > top + dispH) return null
                                return BlurPoint(
                                    x = ((pos.x - left) / dispW).coerceIn(0f, 1f),
                                    y = ((pos.y - top) / dispH).coerceIn(0f, 1f),
                                )
                            }

                            detectDragGestures(
                                onDragStart = { start ->
                                    toNorm(start)?.let { activeBlurPoints = listOf(it) }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    toNorm(change.position)?.let { pt ->
                                        activeBlurPoints = activeBlurPoints + pt
                                    }
                                },
                                onDragEnd = {
                                    if (activeBlurPoints.isNotEmpty()) {
                                        pushEdit(
                                            state.copy(
                                                blurStrokes = state.blurStrokes + BlurStroke(
                                                    points = activeBlurPoints,
                                                    brushRadiusNorm = blurBrushRadius,
                                                    kind = activeBlurKind,
                                                    strength = blurStrength,
                                                ),
                                            ),
                                        )
                                        activeBlurPoints = emptyList()
                                    }
                                },
                                onDragCancel = { activeBlurPoints = emptyList() },
                            )
                        }
                    } else if (activeTab != EditorTab.CROP) {
                        Modifier.pointerInput(activeTab) {
                            detectTapGestures(
                                onPress = {
                                    showOriginal = true
                                    tryAwaitRelease()
                                    showOriginal = false
                                },
                            )
                        }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = previewRequest,
                contentDescription = item.displayName,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.colorMatrix(colorMatrix),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (!showOriginal) {
                            rotationZ = (state.rotationQuarterTurns % 4) * 90f + state.straightenDegrees
                            scaleX = if (state.flipHorizontal) -1f else 1f
                        }
                    },
            )

            val previewStrokes = remember(state.blurStrokes, activeBlurPoints, activeBlurKind, blurStrength, blurBrushRadius) {
                if (activeBlurPoints.isEmpty()) state.blurStrokes
                else state.blurStrokes + BlurStroke(activeBlurPoints, blurBrushRadius, activeBlurKind, blurStrength)
            }
            if (!showOriginal && previewStrokes.isNotEmpty() && blurBaseBitmap != null && previewSize.width > 0) {
                val baseBmp = blurBaseBitmap!!
                val orientedSwap = state.rotationQuarterTurns % 2 != 0
                val imgW = (if (orientedSwap) item.height else item.width).coerceAtLeast(1).toFloat()
                val imgH = (if (orientedSwap) item.width else item.height).coerceAtLeast(1).toFloat()
                val blurPreviewCache = remember(baseBmp, activeBlurKind, (blurStrength * 20f).roundToInt(), state.blurStrokes) {
                    val map = HashMap<Pair<BlurKind, Int>, Bitmap>()
                    previewStrokes.forEach { stroke ->
                        val key = stroke.kind to (stroke.strength * 20f).roundToInt()
                        if (!map.containsKey(key)) {
                            map[key] = EditorEngine.createBlurredBitmap(baseBmp, stroke.kind, stroke.strength)
                        }
                    }
                    map
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = (state.rotationQuarterTurns % 4) * 90f + state.straightenDegrees
                            scaleX = if (state.flipHorizontal) -1f else 1f
                        },
                ) {
                    val fitScale = minOf(size.width / imgW, size.height / imgH)
                    val dispW = imgW * fitScale
                    val dispH = imgH * fitScale
                    val left = (size.width - dispW) * 0.5f
                    val top = (size.height - dispH) * 0.5f
                    val minDim = minOf(dispW, dispH)
                    val sx = dispW / baseBmp.width.toFloat().coerceAtLeast(1f)
                    val sy = dispH / baseBmp.height.toFloat().coerceAtLeast(1f)

                    drawIntoCanvas { canvas ->
                        val nc = canvas.nativeCanvas
                        previewStrokes.forEach { stroke ->
                            if (stroke.points.isEmpty()) return@forEach
                            val key = stroke.kind to (stroke.strength * 20f).roundToInt()
                            val blurred = blurPreviewCache[key] ?: return@forEach
                            val shaderMatrix = android.graphics.Matrix().apply {
                                setScale(sx, sy)
                                postTranslate(left, top)
                            }
                            val shader = BitmapShader(blurred, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                                setLocalMatrix(shaderMatrix)
                            }
                            val strokePx = (stroke.brushRadiusNorm * 2f * minDim).coerceAtLeast(4f)
                            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                setShader(shader)
                                style = android.graphics.Paint.Style.STROKE
                                strokeWidth = strokePx
                                strokeCap = android.graphics.Paint.Cap.ROUND
                                strokeJoin = android.graphics.Paint.Join.ROUND
                            }
                            if (stroke.points.size == 1) {
                                val pt = stroke.points.first()
                                paint.style = android.graphics.Paint.Style.FILL
                                nc.drawCircle(left + pt.x * dispW, top + pt.y * dispH, strokePx * 0.5f, paint)
                            } else {
                                val path = android.graphics.Path()
                                stroke.points.forEachIndexed { idx, pt ->
                                    val px = left + pt.x * dispW
                                    val py = top + pt.y * dispH
                                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                                }
                                nc.drawPath(path, paint)
                            }
                        }
                    }
                }
            }

            if (activeTab == EditorTab.CROP && !showOriginal && previewSize.width > 0) {
                val orientedSwap = state.rotationQuarterTurns % 2 != 0
                val imgW = if (orientedSwap) item.height.coerceAtLeast(1) else item.width.coerceAtLeast(1)
                val imgH = if (orientedSwap) item.width.coerceAtLeast(1) else item.height.coerceAtLeast(1)
                CropOverlay(
                    crop = state.crop,
                    aspectRatio = state.aspectPreset.ratio,
                    imageWidth = imgW,
                    imageHeight = imgH,
                    onCropChange = { updated -> state = state.copy(crop = updated) },
                    onCommit = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (showOriginal) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .viewerGlass(CircleShape)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text("Original", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }

            if (isSaving) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = GalleryPalette.DarkAccent)
                }
            }
        }

        // Controls panel: inset slightly from screen edges with a crisp border so all edges stay visible
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .navigationBarsPadding()
                .padding(bottom = 8.dp)
                .viewerGlass(RoundedCornerShape(24.dp))
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(24.dp),
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (activeTab) {
                EditorTab.CROP -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CropAspectPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = state.aspectPreset == preset,
                                onClick = {
                                    val newCrop = preset.ratio?.let {
                                        EditorEngine.computeCropForAspect(
                                            item.width.coerceAtLeast(100),
                                            item.height.coerceAtLeast(100),
                                            it,
                                        )
                                    } ?: NormalizedCropRect()
                                    pushEdit(state.copy(aspectPreset = preset, crop = newCrop))
                                },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GalleryPalette.DarkAccent.copy(alpha = 0.28f),
                                    selectedLabelColor = GalleryPalette.DarkAccent,
                                    labelColor = Color.White.copy(alpha = 0.85f),
                                ),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        EditorPillAction(GalleryIcons.RotateRight, "90°") {
                            pushEdit(state.copy(rotationQuarterTurns = (state.rotationQuarterTurns + 1) % 4))
                        }
                        EditorPillAction(GalleryIcons.Flip, "Flip") {
                            pushEdit(state.copy(flipHorizontal = !state.flipHorizontal))
                        }
                        Slider(
                            value = state.straightenDegrees,
                            onValueChange = { state = state.copy(straightenDegrees = it) },
                            valueRange = -30f..30f,
                            colors = SliderDefaults.colors(
                                thumbColor = GalleryPalette.DarkAccent,
                                activeTrackColor = GalleryPalette.DarkAccent,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${state.straightenDegrees.toInt()}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.width(30.dp),
                        )
                    }
                }
                EditorTab.ADJUST -> {
                    val value = when (activeAdjust) {
                        AdjustField.BRIGHTNESS -> state.brightness
                        AdjustField.CONTRAST -> state.contrast
                        AdjustField.SATURATION -> state.saturation
                        AdjustField.WARMTH -> state.warmth
                        AdjustField.VIGNETTE -> state.vignette
                    }
                    val displayValue = (value * 100f).roundToInt()
                    val formattedValue = if (displayValue > 0) "+$displayValue" else "$displayValue"
                    val isModified = abs(value) > 0.005f
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${activeAdjust.label}: $formattedValue",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                        TextButton(
                            enabled = isModified,
                            onClick = {
                                val resetState = when (activeAdjust) {
                                    AdjustField.BRIGHTNESS -> state.copy(brightness = 0f)
                                    AdjustField.CONTRAST -> state.copy(contrast = 0f)
                                    AdjustField.SATURATION -> state.copy(saturation = 0f)
                                    AdjustField.WARMTH -> state.copy(warmth = 0f)
                                    AdjustField.VIGNETTE -> state.copy(vignette = 0f)
                                }
                                pushEdit(resetState)
                            },
                        ) {
                            Text(
                                text = "Reset",
                                color = if (isModified) GalleryPalette.DarkAccent else Color.White.copy(alpha = 0.35f),
                            )
                        }
                    }
                    Slider(
                        value = value,
                        onValueChange = { v ->
                            state = when (activeAdjust) {
                                AdjustField.BRIGHTNESS -> state.copy(brightness = v)
                                AdjustField.CONTRAST -> state.copy(contrast = v)
                                AdjustField.SATURATION -> state.copy(saturation = v)
                                AdjustField.WARMTH -> state.copy(warmth = v)
                                AdjustField.VIGNETTE -> state.copy(vignette = v)
                            }
                        },
                        valueRange = activeAdjust.range,
                        colors = SliderDefaults.colors(
                            thumbColor = GalleryPalette.DarkAccent,
                            activeTrackColor = GalleryPalette.DarkAccent,
                        ),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AdjustField.entries.forEach { field ->
                            val fieldVal = when (field) {
                                AdjustField.BRIGHTNESS -> state.brightness
                                AdjustField.CONTRAST -> state.contrast
                                AdjustField.SATURATION -> state.saturation
                                AdjustField.WARMTH -> state.warmth
                                AdjustField.VIGNETTE -> state.vignette
                            }
                            val fieldInt = (fieldVal * 100f).roundToInt()
                            val chipLabel = if (fieldInt == 0) {
                                field.label
                            } else if (fieldInt > 0) {
                                "${field.label} +$fieldInt"
                            } else {
                                "${field.label} $fieldInt"
                            }
                            FilterChip(
                                selected = activeAdjust == field,
                                onClick = { activeAdjust = field },
                                label = { Text(chipLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GalleryPalette.DarkAccent.copy(alpha = 0.28f),
                                    selectedLabelColor = GalleryPalette.DarkAccent,
                                    labelColor = Color.White.copy(alpha = 0.85f),
                                ),
                            )
                        }
                    }
                }
                EditorTab.FILTER -> {
                    val filterThumbRequest = remember(item.id, item.contentUri) {
                        ImageRequest.Builder(context)
                            .data(item.contentUri)
                            .size(CoilSize(160, 160))
                            .precision(Precision.INEXACT)
                            .allowHardware(true)
                            .crossfade(false)
                            .memoryCacheKey("editor_filter_thumb_${item.id}")
                            .build()
                    }
                    if (state.filter != FilterPreset.NONE) {
                        Slider(
                            value = state.filterIntensity,
                            onValueChange = { state = state.copy(filterIntensity = it) },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = GalleryPalette.DarkAccent,
                                activeTrackColor = GalleryPalette.DarkAccent,
                            ),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilterPreset.entries.forEach { preset ->
                            val isSelected = state.filter == preset
                            val presetMatrix = remember(preset) {
                                ColorMatrix(
                                    EditorEngine.buildColorMatrixValues(
                                        EditState(filter = preset, filterIntensity = 1f),
                                    ),
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(68.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { pushEdit(state.copy(filter = preset)) }
                                    .padding(vertical = 2.dp),
                            ) {
                                AsyncImage(
                                    model = filterThumbRequest,
                                    contentDescription = preset.label,
                                    contentScale = ContentScale.Crop,
                                    colorFilter = ColorFilter.colorMatrix(presetMatrix),
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) GalleryPalette.DarkAccent else Color.White.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(10.dp),
                                        ),
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = if (isSelected) GalleryPalette.DarkAccent else Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                EditorTab.BLUR -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Strength: ${(blurStrength * 100f).roundToInt()}%  •  Brush: ${(blurBrushRadius * 100f).roundToInt()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                        TextButton(
                            enabled = state.blurStrokes.isNotEmpty(),
                            onClick = { pushEdit(state.copy(blurStrokes = emptyList())) },
                        ) {
                            Text(
                                text = "Clear",
                                color = if (state.blurStrokes.isNotEmpty()) GalleryPalette.DarkAccent else Color.White.copy(alpha = 0.35f),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Strength", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f), modifier = Modifier.width(54.dp))
                        Slider(
                            value = blurStrength,
                            onValueChange = { blurStrength = it },
                            valueRange = 0.1f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = GalleryPalette.DarkAccent,
                                activeTrackColor = GalleryPalette.DarkAccent,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Brush", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f), modifier = Modifier.width(54.dp))
                        Slider(
                            value = blurBrushRadius,
                            onValueChange = { blurBrushRadius = it },
                            valueRange = 0.03f..0.18f,
                            colors = SliderDefaults.colors(
                                thumbColor = GalleryPalette.DarkAccent,
                                activeTrackColor = GalleryPalette.DarkAccent,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BlurKind.entries.forEach { kind ->
                            FilterChip(
                                selected = activeBlurKind == kind,
                                onClick = { activeBlurKind = kind },
                                label = { Text(kind.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GalleryPalette.DarkAccent.copy(alpha = 0.28f),
                                    selectedLabelColor = GalleryPalette.DarkAccent,
                                    labelColor = Color.White.copy(alpha = 0.85f),
                                ),
                            )
                        }
                    }
                }
            }

            // Bottom tool tab switcher (`Segmented` control matching rust-glass)
            androidx.compose.runtime.CompositionLocalProvider(LocalSurface provides RustGlassSurface.glass(1f)) {
                RustGlassSegmented(
                    labels = EditorTab.entries.map { it.label },
                    selectedIndex = activeTab.ordinal,
                    onSelect = { idx -> activeTab = EditorTab.entries[idx] },
                )
            }
        }
    }

    if (showExportSheet) {
        ResizeExportSheet(
            sourceWidth = (item.width.coerceAtLeast(100) * state.crop.width).toInt(),
            sourceHeight = (item.height.coerceAtLeast(100) * state.crop.height).toInt(),
            onDismiss = { showExportSheet = false },
            onConfirm = { spec ->
                showExportSheet = false
                isSaving = true
                scope.launch {
                    val saved = EditorEngine.renderAndSaveCopy(context, item, state, spec)
                    isSaving = false
                    if (saved != null) onSavedCopy(saved)
                }
            },
        )
    }
}

private fun computeFittedImageRect(
    containerW: Float,
    containerH: Float,
    imageW: Int,
    imageH: Int,
): androidx.compose.ui.geometry.Rect {
    if (containerW <= 0f || containerH <= 0f || imageW <= 0 || imageH <= 0) {
        return androidx.compose.ui.geometry.Rect(0f, 0f, containerW, containerH)
    }
    val imgAspect = imageW.toFloat() / imageH.toFloat()
    val boxAspect = containerW / containerH
    val drawW: Float
    val drawH: Float
    if (imgAspect > boxAspect) {
        drawW = containerW
        drawH = containerW / imgAspect
    } else {
        drawH = containerH
        drawW = containerH * imgAspect
    }
    val left = (containerW - drawW) * 0.5f
    val top = (containerH - drawH) * 0.5f
    return androidx.compose.ui.geometry.Rect(left, top, left + drawW, top + drawH)
}

@Composable
private fun CropOverlay(
    crop: NormalizedCropRect,
    aspectRatio: Float?,
    imageWidth: Int,
    imageHeight: Int,
    onCropChange: (NormalizedCropRect) -> Unit,
    onCommit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Keep live state references so pointerInput(Unit) NEVER cancels mid-drag when crop updates!
    val latestCrop by rememberUpdatedState(crop)
    val latestAspect by rememberUpdatedState(aspectRatio)
    val latestImgW by rememberUpdatedState(imageWidth)
    val latestImgH by rememberUpdatedState(imageHeight)
    val latestOnCropChange by rememberUpdatedState(onCropChange)
    val latestOnCommit by rememberUpdatedState(onCommit)

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            var handle = 0 // 1=TL, 2=TR, 3=BL, 4=BR, 5=MOVE
            val touchRadiusPx = 32.dp.toPx()
            val touchRadiusSq = touchRadiusPx * touchRadiusPx
            detectDragGestures(
                onDragStart = { start ->
                    val rect = computeFittedImageRect(
                        size.width.toFloat(),
                        size.height.toFloat(),
                        latestImgW,
                        latestImgH,
                    )
                    val c = latestCrop
                    val l = rect.left + c.left * rect.width
                    val t = rect.top + c.top * rect.height
                    val r = rect.left + c.right * rect.width
                    val b = rect.top + c.bottom * rect.height

                    fun distSq(px: Float, py: Float): Float {
                        val dx = start.x - px
                        val dy = start.y - py
                        return dx * dx + dy * dy
                    }

                    val dTL = distSq(l, t)
                    val dTR = distSq(r, t)
                    val dBL = distSq(l, b)
                    val dBR = distSq(r, b)
                    val best = minOf(dTL, dTR, dBL, dBR)
                    handle = when {
                        best <= touchRadiusSq && best == dTL -> 1
                        best <= touchRadiusSq && best == dTR -> 2
                        best <= touchRadiusSq && best == dBL -> 3
                        best <= touchRadiusSq && best == dBR -> 4
                        start.x in l..r && start.y in t..b -> 5
                        else -> 0
                    }
                },
                onDragEnd = {
                    if (handle != 0) latestOnCommit()
                    handle = 0
                },
                onDragCancel = {
                    handle = 0
                },
                onDrag = { change, drag ->
                    if (handle == 0) return@detectDragGestures
                    change.consume()
                    val rect = computeFittedImageRect(
                        size.width.toFloat(),
                        size.height.toFloat(),
                        latestImgW,
                        latestImgH,
                    )
                    val rw = rect.width.coerceAtLeast(1f)
                    val rh = rect.height.coerceAtLeast(1f)
                    val dx = drag.x / rw
                    val dy = drag.y / rh
                    val c = latestCrop
                    val minSize = 0.12f
                    val raw = when (handle) {
                        1 -> c.copy(
                            left = (c.left + dx).coerceIn(0f, c.right - minSize),
                            top = (c.top + dy).coerceIn(0f, c.bottom - minSize),
                        )
                        2 -> c.copy(
                            right = (c.right + dx).coerceIn(c.left + minSize, 1f),
                            top = (c.top + dy).coerceIn(0f, c.bottom - minSize),
                        )
                        3 -> c.copy(
                            left = (c.left + dx).coerceIn(0f, c.right - minSize),
                            bottom = (c.bottom + dy).coerceIn(c.top + minSize, 1f),
                        )
                        4 -> c.copy(
                            right = (c.right + dx).coerceIn(c.left + minSize, 1f),
                            bottom = (c.bottom + dy).coerceIn(c.top + minSize, 1f),
                        )
                        5 -> {
                            val w = c.width
                            val h = c.height
                            val nl = (c.left + dx).coerceIn(0f, 1f - w)
                            val nt = (c.top + dy).coerceIn(0f, 1f - h)
                            NormalizedCropRect(nl, nt, nl + w, nt + h)
                        }
                        else -> c
                    }.clamped()

                    val targetRatio = latestAspect
                    val updated = if (targetRatio != null && handle in 1..4) {
                        // Lock pixel aspect ratio relative to actual image dimensions
                        val desiredNormRatio = targetRatio / (rw / rh).coerceAtLeast(0.01f)
                        val w = raw.width.coerceAtLeast(minSize)
                        val h = (w / desiredNormRatio).coerceIn(minSize, 1f)
                        when (handle) {
                            1 -> NormalizedCropRect((c.right - w).coerceAtLeast(0f), (c.bottom - h).coerceAtLeast(0f), c.right, c.bottom)
                            2 -> NormalizedCropRect(c.left, (c.bottom - h).coerceAtLeast(0f), (c.left + w).coerceAtMost(1f), c.bottom)
                            3 -> NormalizedCropRect((c.right - w).coerceAtLeast(0f), c.top, c.right, (c.top + h).coerceAtMost(1f))
                            else -> NormalizedCropRect(c.left, c.top, (c.left + w).coerceAtMost(1f), (c.top + h).coerceAtMost(1f))
                        }.clamped()
                    } else {
                        raw
                    }
                    latestOnCropChange(updated)
                },
            )
        },
    ) {
        val rect = computeFittedImageRect(size.width, size.height, imageWidth, imageHeight)
        val l = rect.left + crop.left * rect.width
        val t = rect.top + crop.top * rect.height
        val r = rect.left + crop.right * rect.width
        val b = rect.top + crop.bottom * rect.height
        val shade = Color.Black.copy(alpha = 0.56f)
        // Outer dimmed scrim relative to actual fitted image bounds
        drawRect(shade, Offset(rect.left, rect.top), Size(rect.width, (t - rect.top).coerceAtLeast(0f)))
        drawRect(shade, Offset(rect.left, b), Size(rect.width, (rect.bottom - b).coerceAtLeast(0f)))
        drawRect(shade, Offset(rect.left, t), Size((l - rect.left).coerceAtLeast(0f), (b - t).coerceAtLeast(0f)))
        drawRect(shade, Offset(r, t), Size((rect.right - r).coerceAtLeast(0f), (b - t).coerceAtLeast(0f)))
        // Crisp border + rule-of-thirds guides
        drawRect(GalleryPalette.DarkAccent, Offset(l, t), Size((r - l).coerceAtLeast(1f), (b - t).coerceAtLeast(1f)), style = Stroke(width = 2.dp.toPx()))
        val guideColor = Color.White.copy(alpha = 0.38f)
        for (i in 1..2) {
            val gx = l + (r - l) * i / 3f
            val gy = t + (b - t) * i / 3f
            drawLine(guideColor, Offset(gx, t), Offset(gx, b), strokeWidth = 1.dp.toPx())
            drawLine(guideColor, Offset(l, gy), Offset(r, gy), strokeWidth = 1.dp.toPx())
        }
        // Crisp corner handles
        val cornerR = 7.dp.toPx()
        listOf(Offset(l, t), Offset(r, t), Offset(l, b), Offset(r, b)).forEach { pt ->
            drawCircle(Color.White, radius = cornerR + 1.5.dp.toPx(), center = pt)
            drawCircle(GalleryPalette.DarkAccent, radius = cornerR, center = pt)
        }
    }
}

@Composable
private fun EditorIconBtn(
    icon: ImageVector,
    desc: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun EditorPillAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}
