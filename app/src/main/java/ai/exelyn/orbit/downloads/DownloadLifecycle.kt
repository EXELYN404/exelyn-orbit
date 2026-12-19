package ai.exelyn.orbit.downloads

import android.app.NotificationManager
import android.content.Context
import ai.exelyn.orbit.R
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

internal class DownloadStop(val status: DownloadStatus, val wait: DownloadWait)

internal object DownloadLifecycle {

    private val IMMEDIATE_STOP_STATUSES = setOf(DownloadStatus.DOWNLOADING, DownloadStatus.ALLOCATING)
    private val PAUSED = DownloadStop(DownloadStatus.PAUSED, DownloadWait.NONE)

    private val stops: MutableMap<Int, DownloadStop> = ConcurrentHashMap()

    fun isStopping(id: Int): Boolean = id in stops

    fun requestRequeue(id: Int) {
        stops[id] = DownloadStop(DownloadStatus.QUEUED, DownloadWait.NONE)
    }

    fun forget(id: Int) {
        stops.remove(id)
    }

    fun holdStopping(item: DownloadItem): DownloadItem {
        val stop = stops[item.id] ?: return item
        return if (item.status in IMMEDIATE_STOP_STATUSES) {
            item.copy(status = stop.status, wait = stop.wait, speedBytesPerSec = 0L)
        } else item
    }

    fun hasWaiting(wait: DownloadWait): Boolean =
        stops.values.any { it.wait == wait } ||
            OrbitDownloadManager.downloadsFlow.value.any { it.status == DownloadStatus.PAUSED && it.wait == wait }

    fun resumeWaiting(context: Context, wait: DownloadWait) {
        OrbitDownloadManager.downloadsFlow.value
            .filter { it.status == DownloadStatus.PAUSED && it.wait == wait }
            .forEach { resume(context, it.id) }
    }

    suspend fun resumeSystemPaused(context: Context) {
        OrbitDownloadManager.init(context).join()
        resumeWaiting(context, DownloadWait.SYSTEM)
    }

    fun pausesOnMetered(item: DownloadItem): Boolean = item.unmeteredOnly && item.status in DownloadStatus.TRANSFER_PHASE

    fun onUnmeteredOnlyChanged(context: Context, id: Int) {
        val item = OrbitDownloadManager.latestItem(id) ?: return
        when {
            pausesOnMetered(item) && !DownloadNetworkMonitor.isNetworkUnmetered(context) -> pause(context, id, DownloadWait.UNMETERED)
            item.status == DownloadStatus.PAUSED && item.wait == DownloadWait.UNMETERED -> resumeIfWaitIsOver(context, id)
            item.status == DownloadStatus.QUEUED -> OrbitDownloadManager.tryDequeueNext(context)
        }
    }

    private fun resumeIfWaitIsOver(context: Context, id: Int) {
        val item = OrbitDownloadManager.latestItem(id) ?: return
        if (item.status == DownloadStatus.PAUSED && waitIsOver(context, item)) resume(context, id)
    }

    private fun waitIsOver(context: Context, item: DownloadItem): Boolean = when (item.wait) {
        DownloadWait.NETWORK -> DownloadNetworkMonitor.isNetworkAvailable(context)
        DownloadWait.UNMETERED -> !item.unmeteredOnly || DownloadNetworkMonitor.isNetworkUnmetered(context)
        DownloadWait.SCHEDULE -> DownloadScheduleMonitor.isWithinWindow(context)
        else -> false
    }

    fun pause(context: Context, id: Int, wait: DownloadWait = DownloadWait.NONE) {
        val item = OrbitDownloadManager.latestItem(id) ?: return
        DownloadLog.i(id, "USER") { "Pause requested while ${item.status.name.lowercase()}" + if (wait != DownloadWait.NONE) " · waiting for ${wait.name.lowercase()}" else "" }
        val pending = stops[id]
        if (pending != null && pending.status == DownloadStatus.QUEUED) {
            stops[id] = DownloadStop(DownloadStatus.PAUSED, wait)
            val paused = item.copy(status = DownloadStatus.PAUSED, wait = wait, speedBytesPerSec = 0L)
            OrbitDownloadManager.publish(paused)
            OrbitDownloadManager.persistLater(paused)
            return
        }
        when {
            item.status == DownloadStatus.QUEUED -> {
                val paused = item.copy(status = DownloadStatus.PAUSED, wait = wait)
                OrbitDownloadManager.publish(paused)
                OrbitDownloadManager.persistLater(paused)
            }
            item.status in IMMEDIATE_STOP_STATUSES -> {
                stops[id] = DownloadStop(DownloadStatus.PAUSED, wait)
                val paused = item.withClockStopped().copy(status = DownloadStatus.PAUSED, wait = wait, speedBytesPerSec = 0L)
                OrbitDownloadManager.publish(paused)
                OrbitDownloadManager.persistLater(paused)
                OrbitDownloadManager.cancelCalls(id)
            }
            item.status == DownloadStatus.RETRYING || item.status == DownloadStatus.CONNECTING -> {
                OrbitDownloadManager.stopWorker(id)
                val paused = item.withClockStopped().copy(
                    status = DownloadStatus.PAUSED, retryDelaySec = 0, retryAttempt = 0, wait = wait, speedBytesPerSec = 0L
                )
                OrbitDownloadManager.publish(paused)
                OrbitDownloadManager.persistLater(paused)
                DownloadNotificationHelper.showStoppedNotification(context, paused)
                OrbitDownloadManager.tryDequeueNext(context)
            }
            item.status in DownloadStatus.ACTIVELY_WORKING -> stops[id] = DownloadStop(DownloadStatus.PAUSED, wait)
            item.status == DownloadStatus.PAUSED && item.wait != wait -> {
                if (item.wait == DownloadWait.CUSTOM_SCHEDULE) DownloadCustomScheduleMonitor.cancel(context, id)
                val paused = item.copy(wait = wait)
                context.getSystemService(NotificationManager::class.java).cancel(id)
                OrbitDownloadManager.publish(paused)
                OrbitDownloadManager.persistLater(paused)
            }
        }
    }

    fun suspendAll(context: Context) {
        val downloads = OrbitDownloadManager.downloadsFlow.value
        downloads
            .filter { it.status == DownloadStatus.PAUSED && it.wait == DownloadWait.CUSTOM_SCHEDULE }
            .forEach { DownloadCustomScheduleMonitor.cancel(context, it.id) }
        val (queued, working) = downloads
            .filter { it.status in DownloadStatus.RUNNING_OR_QUEUED }
            .partition { it.status == DownloadStatus.QUEUED }
        (queued + working).forEach { pause(context, it.id) }
    }

    fun resume(context: Context, id: Int) {
        val item = OrbitDownloadManager.latestItem(id) ?: return
        if (item.status != DownloadStatus.PAUSED) return
        DownloadLog.i(id, "USER") { "Resume requested" }
        stops.remove(id)
        DownloadCustomScheduleMonitor.cancel(context, id)
        if (item.url == "blob:") {
            OrbitDownloadManager.resumePausedBlob(context, item)
            return
        }
        dispatch(context, item, OrbitDownloadManager::publish)
    }

    fun dispatch(context: Context, source: DownloadItem, record: (DownloadItem) -> Unit) {
        val wait = when {
            source.scheduledStartAtMillis > System.currentTimeMillis() -> DownloadWait.CUSTOM_SCHEDULE
            source.scheduledStartAtMillis == 0L && !DownloadScheduleMonitor.isWithinWindow(context) -> DownloadWait.SCHEDULE
            source.unmeteredOnly && !DownloadNetworkMonitor.isNetworkUnmetered(context) -> DownloadWait.UNMETERED
            else -> DownloadWait.NONE
        }
        if (wait != DownloadWait.NONE) {
            val waiting = (if (wait == DownloadWait.CUSTOM_SCHEDULE) source else source.copy(scheduledStartAtMillis = 0L))
                .copy(status = DownloadStatus.PAUSED, wait = wait)
            DownloadLog.i(waiting.id, if (wait == DownloadWait.UNMETERED) "NETWORK" else "SCHEDULE") {
                when (wait) {
                    DownloadWait.CUSTOM_SCHEDULE -> "Waiting for scheduled start at ${DownloadLog.formatTime(waiting.scheduledStartAtMillis)}"
                    DownloadWait.SCHEDULE -> "Outside the download schedule window; waiting"
                    else -> "Wi-Fi only download on a metered network; waiting for Wi-Fi"
                }
            }
            record(waiting)
            OrbitDownloadManager.persistLater(waiting)
            if (wait == DownloadWait.CUSTOM_SCHEDULE) DownloadCustomScheduleMonitor.schedule(context, waiting.id, waiting.scheduledStartAtMillis)
            DownloadNotificationHelper.showStoppedNotification(context, waiting)
            DownloadForegroundService.start(context)
            return
        }
        val current = source.copy(scheduledStartAtMillis = 0L, wait = DownloadWait.NONE)
        if (OrbitDownloadManager.activeCount() >= OrbitDownloadManager.concurrentLimit(context)) {
            val queued = current.copy(status = DownloadStatus.QUEUED)
            DownloadLog.i(queued.id, "QUEUE") { "Queued · ${OrbitDownloadManager.activeCount()} of ${OrbitDownloadManager.concurrentLimit(context)} download slots busy" }
            record(queued)
            OrbitDownloadManager.persistLater(queued)
            DownloadNotificationHelper.showStoppedNotification(context, queued)
            DownloadForegroundService.start(context)
            return
        }
        val started = current.copy(status = DownloadStatus.CONNECTING, speedBytesPerSec = 0L)
        DownloadLog.i(started.id, "START") { "Starting immediately (${if (started.isStream) "stream" else "direct"} download)" }
        record(started)
        DownloadNotificationHelper.showProgressNotification(context, started)
        DownloadForegroundService.start(context)
        OrbitDownloadManager.launch(context, started)
    }

    suspend fun settleStopped(context: Context, item: DownloadItem) {
        val stop = stops.remove(item.id) ?: PAUSED
        park(context, item.withClockStopped().copy(status = stop.status, wait = stop.wait, speedBytesPerSec = 0L))
        if (stop.wait != DownloadWait.NONE) resumeIfWaitIsOver(context, item.id)
    }

    suspend fun park(context: Context, item: DownloadItem) {
        OrbitDownloadManager.persistDownload(item)
        OrbitDownloadManager.publish(item)
        DownloadNotificationHelper.showStoppedNotification(context, item)
        OrbitDownloadManager.tryDequeueNext(context)
    }

    suspend fun complete(context: Context, item: DownloadItem) {
        val done = item.withClockStopped().copy(status = DownloadStatus.COMPLETE, completedAt = System.currentTimeMillis())
        OrbitDownloadManager.persistDownload(done)
        OrbitDownloadManager.publish(done)
        OrbitDownloadManager.onDownloadCompleted(context, done)
        OrbitDownloadManager.tryDequeueNext(context)
    }

    suspend fun fail(context: Context, item: DownloadItem, failure: DownloadFailure, scheduleRetry: Boolean = true) =
        fail(context, item, failure.message, scheduleRetry, failure.kind)

    suspend fun fail(
        context: Context,
        item: DownloadItem,
        message: String,
        scheduleRetry: Boolean = true,
        kind: FailureKind? = null
    ) {
        currentCoroutineContext().ensureActive()
        if (OrbitDownloadManager.isStale(item)) return
        val initialItem = item.withClockStopped()
        val ctx = OrbitDownloadManager.appContext ?: context
        val id = initialItem.id
        val failureKind = kind ?: DownloadRetryPolicy.kindOfMessage(message)
        val settings = RetrySettings.read(ctx, OrbitDownloadManager.withLiveSettings(initialItem).retryEnabled)
        val decision = DownloadRetryPolicy.decide(
            kind = failureKind,
            attempt = initialItem.retryAttempt,
            settings = settings,
            retryable = scheduleRetry && initialItem.generation != 0L && !OrbitDownloadManager.isRemoved(id),
            networkAvailable = DownloadNetworkMonitor.isNetworkAvailable(ctx),
            resumable = initialItem.resumable
        )
        val serverError = failureKind == FailureKind.SERVER_REJECTED
        val displayMessage = if (failureKind == FailureKind.DISK_FULL) ctx.getString(R.string.download_error_disk_full) else message

        if (decision is RetryDecision.WaitForNetwork) {
            DownloadLog.w(id, "NETWORK") { "No network after error \"$message\"; waiting for a connection" }
            park(
                ctx,
                initialItem.copy(
                    status = DownloadStatus.PAUSED, wait = DownloadWait.NETWORK, speedBytesPerSec = 0L,
                    retryAttempt = 0, retryDelaySec = 0, errorMessage = null
                )
            )
            resumeIfWaitIsOver(ctx, id)
            return
        }

        DownloadLog.i(id, "RETRY") {
            "Error \"$message\" · ${failureKind.name.lowercase()} · retry enabled ${settings.enabled} · " +
                "attempt ${initialItem.retryAttempt + 1}/${if (settings.maxAttempts == 0) "∞" else settings.maxAttempts} · " +
                if (decision is RetryDecision.Retry) "retrying in ${decision.delaySeconds}s" else "giving up"
        }
        if (decision is RetryDecision.Retry) {
            val retrying = initialItem.copy(
                retryAttempt = initialItem.retryAttempt + 1,
                status = DownloadStatus.RETRYING,
                retryDelaySec = decision.delaySeconds.toInt(),
                lastErrorWasServerError = serverError,
                errorMessage = displayMessage,
                speedBytesPerSec = 0L
            )
            OrbitDownloadManager.persistDownload(retrying)
            OrbitDownloadManager.publish(retrying)
            if (retrying.retryAttempt == 1) DownloadNotificationHelper.showRetryingNotification(ctx, retrying)
            delay(decision.delaySeconds * 1000L)
            when {
                OrbitDownloadManager.isRemoved(id) || OrbitDownloadManager.isStale(retrying) -> Unit
                isStopping(id) -> settleStopped(context, retrying.copy(retryDelaySec = 0))
                else -> {
                    val next = OrbitDownloadManager.withLiveSettings(retrying.copy(retryDelaySec = 0))
                    OrbitDownloadManager.publish(next)
                    OrbitDownloadManager.requestNextAttempt(next)
                }
            }
            return
        }
        if (OrbitDownloadManager.isRemoved(id)) return
        val failed = initialItem.copy(
            retryAttempt = 0, status = DownloadStatus.FAILED,
            lastErrorWasServerError = serverError, errorMessage = displayMessage
        )
        OrbitDownloadManager.persistDownload(failed)
        OrbitDownloadManager.publish(failed)
        DownloadNotificationHelper.showFailedNotification(context, failed)
        OrbitDownloadManager.tryDequeueNext(context)
    }
}
