package ai.exelyn.orbit.util

import android.app.ActivityManager
import android.app.NotificationManager
import android.app.job.JobScheduler
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.Process
import androidx.work.WorkManager
import ai.exelyn.orbit.browser.media.BackgroundPlaybackService
import ai.exelyn.orbit.downloads.DownloadForegroundService
import ai.exelyn.orbit.downloads.DownloadLifecycle
import ai.exelyn.orbit.privacy.PrivacyGuard

object OrbitExit {

    private const val KILL_DELAY_MS = 500L

    fun run(context: Context) {
        val app = context.applicationContext
        PrivacyGuard.markExitClearPending(app)
        DownloadLifecycle.suspendAll(app)
        WorkManager.getInstance(app).cancelAllWork()
        app.getSystemService(ActivityManager::class.java).appTasks.forEach { it.finishAndRemoveTask() }
        Handler(Looper.getMainLooper()).postDelayed({ terminate(app) }, KILL_DELAY_MS)
    }

    private fun terminate(context: Context) {
        context.stopService(Intent(context, DownloadForegroundService::class.java))
        context.stopService(Intent(context, BackgroundPlaybackService::class.java))
        context.getSystemService(JobScheduler::class.java)?.cancelAll()
        context.getSystemService(NotificationManager::class.java).cancelAll()
        val ownPid = Process.myPid()
        context.getSystemService(ActivityManager::class.java).runningAppProcesses.orEmpty()
            .filter { it.pid != ownPid }
            .forEach { Process.killProcess(it.pid) }
        Process.killProcess(ownPid)
    }
}
