package com.gallery.app.feature.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.gallery.app.core.designsystem.GalleryPalette
import com.gallery.app.data.mediastore.MediaStoreOps

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResizeExportSheet(
    sourceWidth: Int,
    sourceHeight: Int,
    initialSpec: ExportResizeSpec = ExportResizeSpec(),
    confirmLabel: String = "Save copy",
    onDismiss: () -> Unit,
    onConfirm: (ExportResizeSpec) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var spec by remember { mutableStateOf(initialSpec) }
    val (outW, outH) = remember(sourceWidth, sourceHeight, spec) {
        EditorEngine.computeResizedDimensions(sourceWidth, sourceHeight, spec)
    }
    val estBytes = remember(outW, outH, spec) {
        EditorEngine.estimateBytes(outW, outH, spec)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xF01C1C22),
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Resize before export", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(
                    text = "$outW × $outH  •  ~${MediaStoreOps.formatBytes(estBytes)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = GalleryPalette.DarkAccent,
                )
            }

            Text("Max dimension", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.7f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportSizePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = spec.maxEdgePx == preset.maxEdgePx,
                        onClick = { spec = spec.copy(maxEdgePx = preset.maxEdgePx, scalePercent = 100) },
                        label = { Text(preset.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GalleryPalette.DarkAccent.copy(alpha = 0.28f),
                            selectedLabelColor = GalleryPalette.DarkAccent,
                            labelColor = Color.White.copy(alpha = 0.85f),
                        ),
                    )
                }
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Scale", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.7f))
                    Text("${spec.scalePercent}%", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
                Slider(
                    value = spec.scalePercent.toFloat(),
                    onValueChange = { spec = spec.copy(scalePercent = it.toInt()) },
                    valueRange = 25f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = GalleryPalette.DarkAccent,
                        activeTrackColor = GalleryPalette.DarkAccent,
                    ),
                )
            }

            Text("Format", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.7f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportFormat.entries.forEach { format ->
                    FilterChip(
                        selected = spec.format == format,
                        onClick = { spec = spec.copy(format = format) },
                        label = { Text(format.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GalleryPalette.DarkAccent.copy(alpha = 0.28f),
                            selectedLabelColor = GalleryPalette.DarkAccent,
                            labelColor = Color.White.copy(alpha = 0.85f),
                        ),
                    )
                }
            }

            if (spec.format != ExportFormat.PNG) {
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Quality", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.7f))
                        Text("${spec.quality}%", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                    Slider(
                        value = spec.quality.toFloat(),
                        onValueChange = { spec = spec.copy(quality = it.toInt()) },
                        valueRange = 40f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = GalleryPalette.DarkAccent,
                            activeTrackColor = GalleryPalette.DarkAccent,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = { onConfirm(spec) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GalleryPalette.DarkAccent,
                    contentColor = GalleryPalette.DarkOnAccent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text(confirmLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
