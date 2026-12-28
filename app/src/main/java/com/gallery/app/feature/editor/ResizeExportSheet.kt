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
import com.gallery.app.core.designsystem.LocalSurface
import com.gallery.app.core.designsystem.RustGlassSurface
import com.gallery.app.core.designsystem.squircle
import com.gallery.app.core.ui.RustButtonKind
import com.gallery.app.core.ui.RustButtonSize
import com.gallery.app.core.ui.RustGlassButton
import com.gallery.app.core.ui.RustGlassSegmented
import com.gallery.app.core.ui.RustGlassSlider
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
        containerColor = GalleryPalette.DarkOpaqueSheet,
        contentColor = Color.White,
        shape = squircle(30.dp),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalSurface provides RustGlassSurface.content(dark = true)) {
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
                        color = GalleryPalette.Blue,
                    )
                }

                Text("Max dimension", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.62f))
                RustGlassSegmented(
                    labels = ExportSizePreset.entries.map { it.label },
                    selectedIndex = ExportSizePreset.entries.indexOfFirst { it.maxEdgePx == spec.maxEdgePx }.coerceAtLeast(0),
                    onSelect = { idx -> spec = spec.copy(maxEdgePx = ExportSizePreset.entries[idx].maxEdgePx, scalePercent = 100) },
                )

                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Scale", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.62f))
                        Text("${spec.scalePercent}%", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                    RustGlassSlider(
                        value = spec.scalePercent.toFloat(),
                        onValueChange = { spec = spec.copy(scalePercent = it.toInt()) },
                        valueRange = 25f..100f,
                        tint = GalleryPalette.Blue,
                    )
                }

                Text("Format", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.62f))
                RustGlassSegmented(
                    labels = ExportFormat.entries.map { it.label },
                    selectedIndex = spec.format.ordinal,
                    onSelect = { idx -> spec = spec.copy(format = ExportFormat.entries[idx]) },
                )

                if (spec.format != ExportFormat.PNG) {
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Quality", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.62f))
                            Text("${spec.quality}%", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                        RustGlassSlider(
                            value = spec.quality.toFloat(),
                            onValueChange = { spec = spec.copy(quality = it.toInt()) },
                            valueRange = 40f..100f,
                            tint = GalleryPalette.Blue,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                RustGlassButton(
                    label = confirmLabel,
                    kind = RustButtonKind.Prominent,
                    size = RustButtonSize.Large,
                    onClick = { onConfirm(spec) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
