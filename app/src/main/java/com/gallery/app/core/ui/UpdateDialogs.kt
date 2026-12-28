package com.gallery.app.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.gallery.app.core.designsystem.GalleryPalette
import com.gallery.app.core.designsystem.LocalIsDarkTheme
import com.gallery.app.core.designsystem.squircle
import com.gallery.app.core.update.UpdateReleaseInfo
import com.gallery.app.data.mediastore.MediaStoreOps

@Composable
fun UpdateAvailableDialog(
    release: UpdateReleaseInfo,
    isDownloading: Boolean,
    downloadProgress: Float,
    errorMessage: String?,
    onUpdateClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val container = if (isDark) GalleryPalette.DarkOpaqueSheet else Color.White

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        containerColor = container,
        shape = squircle(30.dp),
        title = {
            Text(
                text = "Update available • v${release.versionName}",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (release.apkSizeBytes > 0L) {
                    Text(
                        text = "Size: ${MediaStoreOps.formatBytes(release.apkSizeBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = release.releaseNotes,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (isDownloading) {
                    RustGlassProgressBar(
                        progress = downloadProgress,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Downloading & verifying SHA-256… ${(downloadProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = GalleryPalette.Red,
                    )
                }
            }
        },
        confirmButton = {
            RustGlassButton(
                label = if (isDownloading) "Downloading…" else "Update",
                kind = RustButtonKind.Prominent,
                enabled = !isDownloading,
                onClick = onUpdateClick,
            )
        },
        dismissButton = {
            if (!isDownloading) {
                TextButton(onClick = onDismiss) {
                    Text("Later")
                }
            }
        },
    )
}

@Composable
fun InstallPermissionDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val container = if (isDark) GalleryPalette.DarkOpaqueSheet else Color.White

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = container,
        shape = squircle(30.dp),
        title = { Text("Allow installing updates?") },
        text = {
            Text(
                "Gallery installs updates downloaded directly from your GitHub Releases after verifying their SHA-256 checksum. Enable \"Install unknown apps\" for Gallery so PackageInstaller can update the app while keeping all your data.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            RustGlassButton(
                label = "Open Settings",
                kind = RustButtonKind.Prominent,
                onClick = onOpenSettings,
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
