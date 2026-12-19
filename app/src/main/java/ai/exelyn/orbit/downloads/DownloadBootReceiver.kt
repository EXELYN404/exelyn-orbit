package ai.exelyn.orbit.downloads

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class DownloadBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {

            val pendingResult = goAsync()
            val job = OrbitDownloadManager.init(context)
            job.invokeOnCompletion { pendingResult.finish() }
        }
    }
}
