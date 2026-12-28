package com.gallery.app.feature.editor

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.gallery.app.core.designsystem.GalleryPalette
import com.gallery.app.core.designsystem.viewerGlass
import com.gallery.app.core.icons.GalleryIcons
import com.gallery.app.domain.model.MediaItem
import kotlinx.coroutines.launch

private enum class EditorTab(val label: String, val icon: ImageVector) {
    CROP("Crop", GalleryIcons.Crop),
    ADJUST("Adjust", GalleryIcons.Tune),
    FILTER("Filters", GalleryIcons.Filter),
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

    val colorMatrix = remember(state, showOriginal) {
        if (showOriginal) ColorMatrix() else ColorMatrix(EditorEngine.buildColorMatrixValues(state))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E10)),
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

        // Live preview canvas + crop overlay
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .onSizeChanged { previewSize = it }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            if (activeTab != EditorTab.CROP) {
                                showOriginal = true
                                tryAwaitRelease()
                                showOriginal = false
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = item.contentUri,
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

            if (activeTab == EditorTab.CROP && !showOriginal && previewSize.width > 0) {
                CropOverlay(
                    crop = state.crop,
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

        // Controls panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .viewerGlass(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            FilterChip(
                                selected = activeAdjust == field,
                                onClick = { activeAdjust = field },
                                label = { Text(field.label) },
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = state.filter == preset,
                                onClick = { pushEdit(state.copy(filter = preset)) },
                                label = { Text(preset.label) },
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

            // Bottom tool tab switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                EditorTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) GalleryPalette.DarkAccent.copy(alpha = 0.22f) else Color.Transparent)
                            .clickable { activeTab = tab }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) GalleryPalette.DarkAccent else Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) GalleryPalette.DarkAccent else Color.White.copy(alpha = 0.72f),
                        )
                    }
                }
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

@Composable
private fun CropOverlay(
    crop: NormalizedCropRect,
    onCropChange: (NormalizedCropRect) -> Unit,
    onCommit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier.pointerInput(crop) {
            var handle = 0 // 1=TL, 2=TR, 3=BL, 4=BR, 5=MOVE
            detectDragGestures(
                onDragStart = { start ->
                    val nx = (start.x / size.width).coerceIn(0f, 1f)
                    val ny = (start.y / size.height).coerceIn(0f, 1f)
                    val dTL = (nx - crop.left) * (nx - crop.left) + (ny - crop.top) * (ny - crop.top)
                    val dTR = (nx - crop.right) * (nx - crop.right) + (ny - crop.top) * (ny - crop.top)
                    val dBL = (nx - crop.left) * (nx - crop.left) + (ny - crop.bottom) * (ny - crop.bottom)
                    val dBR = (nx - crop.right) * (nx - crop.right) + (ny - crop.bottom) * (ny - crop.bottom)
                    handle = when {
                        dTL < 0.015f -> 1
                        dTR < 0.015f -> 2
                        dBL < 0.015f -> 3
                        dBR < 0.015f -> 4
                        nx in crop.left..crop.right && ny in crop.top..crop.bottom -> 5
                        else -> 0
                    }
                },
                onDragEnd = {
                    handle = 0
                    onCommit()
                },
                onDrag = { change, drag ->
                    change.consume()
                    val dx = drag.x / size.width
                    val dy = drag.y / size.height
                    val updated = when (handle) {
                        1 -> crop.copy(left = crop.left + dx, top = crop.top + dy)
                        2 -> crop.copy(right = crop.right + dx, top = crop.top + dy)
                        3 -> crop.copy(left = crop.left + dx, bottom = crop.bottom + dy)
                        4 -> crop.copy(right = crop.right + dx, bottom = crop.bottom + dy)
                        5 -> {
                            val w = crop.width
                            val h = crop.height
                            val nl = (crop.left + dx).coerceIn(0f, 1f - w)
                            val nt = (crop.top + dy).coerceIn(0f, 1f - h)
                            NormalizedCropRect(nl, nt, nl + w, nt + h)
                        }
                        else -> crop
                    }.clamped()
                    onCropChange(updated)
                },
            )
        },
    ) {
        val l = crop.left * size.width
        val t = crop.top * size.height
        val r = crop.right * size.width
        val b = crop.bottom * size.height
        val shade = Color.Black.copy(alpha = 0.52f)
        // Outer dimmed scrim
        drawRect(shade, Offset.Zero, Size(size.width, t))
        drawRect(shade, Offset(0f, b), Size(size.width, size.height - b))
        drawRect(shade, Offset(0f, t), Size(l, b - t))
        drawRect(shade, Offset(r, t), Size(size.width - r, b - t))
        // Crisp amber border + rule-of-thirds guides
        drawRect(GalleryPalette.DarkAccent, Offset(l, t), Size(r - l, b - t), style = Stroke(width = 2.dp.toPx()))
        val guideColor = Color.White.copy(alpha = 0.35f)
        for (i in 1..2) {
            val gx = l + (r - l) * i / 3f
            val gy = t + (b - t) * i / 3f
            drawLine(guideColor, Offset(gx, t), Offset(gx, b), strokeWidth = 1.dp.toPx())
            drawLine(guideColor, Offset(l, gy), Offset(r, gy), strokeWidth = 1.dp.toPx())
        }
        // Corner handles
        val cornerR = 6.dp.toPx()
        listOf(Offset(l, t), Offset(r, t), Offset(l, b), Offset(r, b)).forEach { pt ->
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
