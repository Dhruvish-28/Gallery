package com.gallery.app.core.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.gallery.app.BuildConfig
import com.gallery.app.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

object UpdateNotifier {
    const val CHANNEL_ID = "gallery_updates"
    private const val NOTIFICATION_ID = 4201

    fun notifyUpdateAvailable(context: Context, release: UpdateReleaseInfo) {
        if (!UpdatePrefs.shouldNotifyVersion(context, release.versionCode)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "App updates",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Notifies when a new Gallery version is published on GitHub Releases."
        }
        manager.createNotificationChannel(channel)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Gallery ${release.versionName} available")
            .setContentText(release.releaseNotes.lineSequence().firstOrNull() ?: "Tap to update Gallery.")
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
        UpdatePrefs.markNotifiedVersion(context, release.versionCode)
    }

    /**
     * Schedules a daily background update check using Android's built-in JobScheduler
     * (zero extra dependencies, battery friendly, survives reboot).
     */
    fun scheduleDailyBackgroundCheck(context: Context) {
        if (BuildConfig.UPDATE_REPO.isBlank()) return
        try {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            val jobId = 9001
            if (scheduler.getPendingJob(jobId) != null) return
            val component = ComponentName(context, UpdateCheckJobService::class.java)
            val info = JobInfo.Builder(jobId, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(24L * 60L * 60L * 1000L)
                .setPersisted(true)
                .build()
            scheduler.schedule(info)
        } catch (_: Throwable) {
        }
    }
}

class UpdateCheckJobService : JobService() {
    private var scope: CoroutineScope? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val repo = BuildConfig.UPDATE_REPO
        if (repo.isBlank()) return false
        val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = jobScope
        jobScope.launch {
            try {
                when (val result = AppUpdater.checkLatestRelease(repo, BuildConfig.VERSION_CODE)) {
                    is UpdateCheckResult.Available -> {
                        UpdatePrefs.markCheckedNow(this@UpdateCheckJobService)
                        UpdateNotifier.notifyUpdateAvailable(this@UpdateCheckJobService, result.release)
                    }
                    is UpdateCheckResult.UpToDate -> UpdatePrefs.markCheckedNow(this@UpdateCheckJobService)
                    else -> Unit
                }
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        scope?.cancel()
        scope = null
        return true
    }
}

class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_STATUS) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirmIntent = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (confirmIntent != null) {
                    try {
                        confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(confirmIntent)
                    } catch (t: Throwable) {
                        Log.w(TAG, "Could not launch PackageInstaller confirmation", t)
                    }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Log.i(TAG, "Gallery update installed successfully.")
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                Log.w(TAG, "Update install status=$status msg=$msg")
            }
        }
    }

    companion object {
        const val ACTION_INSTALL_STATUS = "com.gallery.app.UPDATE_INSTALL_STATUS"
        private const val TAG = "GalleryUpdater"
    }
}
