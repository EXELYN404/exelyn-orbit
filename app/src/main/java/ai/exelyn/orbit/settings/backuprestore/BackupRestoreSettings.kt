package ai.exelyn.orbit.settings.backuprestore

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import ai.exelyn.orbit.R
import ai.exelyn.orbit.settings.common.SettingSpec
import ai.exelyn.orbit.settings.common.SettingsGroupSpec

object BackupRestoreSettings {
    val BACKUP = SettingSpec(R.string.backup_row_title, Icons.Filled.Backup, R.string.backup_row_summary)
    val RESTORE = SettingSpec(R.string.restore_row_title, Icons.Filled.Restore, R.string.restore_row_summary)

    val ACTIONS = SettingsGroupSpec(null, BACKUP, RESTORE)

    val groups = listOf(ACTIONS)
}
