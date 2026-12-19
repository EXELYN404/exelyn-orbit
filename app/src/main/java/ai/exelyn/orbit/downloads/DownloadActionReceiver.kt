package ai.exelyn.orbit.downloads

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class DownloadActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_PAUSE  = "ai.exelyn.orbit.DOWNLOAD_PAUSE"
        const val ACTION_RESUME = "ai.exelyn.orbit.DOWNLOAD_RESUME"
        const val ACTION_CANCEL = "ai.exelyn.orbit.DOWNLOAD_CANCEL"
        const val EXTRA_ID = "download_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ID, -1)
        if (id == -1) return
        val action = intent.action
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        OrbitDownloadManager.init(appContext).invokeOnCompletion {
            try {
                when (action) {
                    ACTION_PAUSE  -> OrbitDownloadManager.pauseByUser(appContext, id)
                    ACTION_RESUME -> OrbitDownloadManager.resume(appContext, id)
                    ACTION_CANCEL -> OrbitDownloadManager.cancel(appContext, id)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
