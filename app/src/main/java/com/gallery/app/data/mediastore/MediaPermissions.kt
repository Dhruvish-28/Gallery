package com.gallery.app.data.mediastore

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.gallery.app.domain.model.MediaAccessState

object MediaPermissions {
    fun canManageMedia(context: Context): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            try {
                MediaStore.canManageMedia(context)
            } catch (_: Throwable) {
                false
            }
    }

    /**
     * Opens the system "Media management" settings screen on Android 12+ so the user can allow
     * one-tap move-to-trash without confirmation dialogs (no Device Admin used).
     */
    fun createManageMediaSettingsIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return Intent(
            Settings.ACTION_REQUEST_MANAGE_MEDIA,
            Uri.parse("package:${context.packageName}"),
        )
    }
    fun requiredPermissions(): Array<String> {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
            )
            else -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
            )
        }
    }

    fun checkAccessState(context: Context): MediaAccessState {
        fun granted(permission: String): Boolean =
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                val full = granted(Manifest.permission.READ_MEDIA_IMAGES) ||
                    granted(Manifest.permission.READ_MEDIA_VIDEO)
                val partial = granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                when {
                    full -> MediaAccessState.GRANTED_FULL
                    partial -> MediaAccessState.GRANTED_PARTIAL
                    else -> MediaAccessState.DENIED
                }
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                val hasMedia = granted(Manifest.permission.READ_MEDIA_IMAGES) ||
                    granted(Manifest.permission.READ_MEDIA_VIDEO)
                if (hasMedia) MediaAccessState.GRANTED_FULL else MediaAccessState.DENIED
            }
            else -> {
                if (granted(Manifest.permission.READ_EXTERNAL_STORAGE)) {
                    MediaAccessState.GRANTED_FULL
                } else {
                    MediaAccessState.DENIED
                }
            }
        }
    }
}
