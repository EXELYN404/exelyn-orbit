package ai.exelyn.orbit.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import ai.exelyn.orbit.downloads.OrbitDownloadManager
import ai.exelyn.orbit.downloads.DownloadStatus
import ai.exelyn.orbit.downloads.DownloadWait
import ai.exelyn.orbit.util.ignoreErrors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

object DownloadsWidgetUpdater {

    private const val UPDATE_INTERVAL_MS = 2000L
    private const val SPEED_STEP_BYTES = 64L * 1024L

    private data class Signature(
        val id: Int,
        val status: DownloadStatus,
        val wait: DownloadWait,
        val percent: Int,
        val speedStep: Long
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun install(context: Context) {
        val app = context.applicationContext
        scope.launch {
            OrbitDownloadManager.downloadsFlow
                .map { items ->
                    items.filter { it.status in DownloadStatus.NOT_FINISHED && !it.isIncognito }
                        .map { Signature(it.id, it.status, it.wait, it.progressPercent, it.speedBytesPerSec / SPEED_STEP_BYTES) }
                }
                .distinctUntilChanged()
                .conflate()
                .collect {
                    ignoreErrors {
                        if (GlanceAppWidgetManager(app).getGlanceIds(DownloadsWidget::class.java).isNotEmpty()) {
                            DownloadsWidget().updateAll(app)
                        }
                    }
                    delay(UPDATE_INTERVAL_MS)
                }
        }
    }
}
