package ai.exelyn.orbit.downloads
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Save

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.R
import ai.exelyn.orbit.browser.sheets.ActionSheetRow
import ai.exelyn.orbit.settings.downloads.DownloadSettingsKeys
import ai.exelyn.orbit.ui.OrbitDialog
import ai.exelyn.orbit.ui.OrbitDialogCancelFooter
import androidx.compose.material.icons.Icons
import ai.exelyn.orbit.util.get

data class DownloadConflictDialogRequest(
    val onAddDuplicate: () -> Unit,
    val onOverride: () -> Unit,
    val onRename: () -> Unit,
    val onUpdateLink: (() -> Unit)? = null
)

internal fun hasUnfinishedDownloadNamed(filename: String): Boolean =
    OrbitDownloadManager.downloadsFlow.value.any { it.status in DownloadStatus.NOT_FINISHED && it.filename == filename }

internal fun resolveDownloadConflict(
    context: Context,
    existingFinished: Boolean,
    request: DownloadConflictDialogRequest
): DownloadConflictDialogRequest? {
    if (!existingFinished) return request
    val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    return when (prefs[DownloadSettingsKeys.DUPLICATE_HANDLING]) {
        DownloadSettingsKeys.DUPLICATE_ADD -> {
            request.onAddDuplicate()
            null
        }
        DownloadSettingsKeys.DUPLICATE_OVERWRITE -> {
            request.onOverride()
            null
        }
        else -> request
    }
}

@Composable
internal fun DownloadConflictDialog(request: DownloadConflictDialogRequest, onDismiss: () -> Unit) {
    OrbitDialog(
        title = stringResource(R.string.download_conflict_title),
        onDismiss = onDismiss,
        footer = { OrbitDialogCancelFooter(onDismiss) }
    ) {
        request.onUpdateLink?.let { onUpdateLink ->
            ActionSheetRow(Icons.Filled.Link, stringResource(R.string.download_conflict_update_link)) { onDismiss(); onUpdateLink() }
        }
        ActionSheetRow(Icons.Filled.Download, stringResource(R.string.download_conflict_add_duplicate)) { onDismiss(); request.onAddDuplicate() }
        ActionSheetRow(Icons.Filled.Save, stringResource(R.string.download_conflict_override)) { onDismiss(); request.onOverride() }
        ActionSheetRow(Icons.Filled.FormatSize, stringResource(R.string.download_conflict_rename)) { onDismiss(); request.onRename() }
    }
}
