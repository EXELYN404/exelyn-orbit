package ai.exelyn.orbit.settings.parental

import ai.exelyn.orbit.settings.common.SettingsGroup
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.R
import ai.exelyn.orbit.parental.ParentalControls
import ai.exelyn.orbit.parental.ParentalGateHost
import ai.exelyn.orbit.parental.ParentalGateRequest
import ai.exelyn.orbit.parental.ParentalPassword
import ai.exelyn.orbit.parental.ParentalPasswordSetDialog
import ai.exelyn.orbit.parental.ParentalPasswordSetRequest
import ai.exelyn.orbit.settings.SettingsActivity
import ai.exelyn.orbit.settings.common.RowDivider
import ai.exelyn.orbit.settings.common.SettingsRow
import ai.exelyn.orbit.settings.common.SettingsScreenScaffold
import ai.exelyn.orbit.ui.OrbitSwitch
import ai.exelyn.orbit.ui.listscreen.ConfirmDialogConfig
import ai.exelyn.orbit.ui.listscreen.ConfirmDialogHost
import ai.exelyn.orbit.ui.theme.LocalOrbitColors

@Composable
fun ParentalControlsPane(activity: SettingsActivity) {
    val colors = LocalOrbitColors.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    var passwordSet by remember { mutableStateOf(ParentalPassword.isSet(activity)) }
    var optionsDialog by remember { mutableStateOf<ConfirmDialogConfig?>(null) }
    var gate by remember { mutableStateOf<ParentalGateRequest?>(null) }
    var setRequest by remember { mutableStateOf<ParentalPasswordSetRequest?>(null) }
    val areaEnabled = remember {
        mutableStateMapOf<String, Boolean>().apply {
            ParentalSettings.AREAS.forEach { put(it.key, ParentalControls.isEnabled(activity, it.key)) }
        }
    }

    fun openSet(changing: Boolean) {
        setRequest = ParentalPasswordSetRequest(changing = changing, onSaved = { passwordSet = true })
    }

    fun confirmChange() {
        gate = ParentalGateRequest(
            title = activity.getString(R.string.parental_password_change_title),
            message = activity.getString(R.string.parental_password_change_message),
            positiveLabel = activity.getString(R.string.restore_action_continue),
            onConfirm = { openSet(changing = true) }
        )
    }

    fun confirmRemoval() {
        gate = ParentalGateRequest(
            title = activity.getString(R.string.parental_password_remove_title),
            message = activity.getString(R.string.parental_password_remove_message),
            positiveLabel = activity.getString(R.string.parental_password_remove_action),
            onConfirm = {
                ParentalPassword.clear(activity)
                passwordSet = false
            }
        )
    }

    fun onPasswordClick() {
        if (!passwordSet) {
            openSet(changing = false)
            return
        }
        optionsDialog = ConfirmDialogConfig(
            title = activity.getString(R.string.parental_password_title),
            message = activity.getString(R.string.parental_password_options_message),
            neutralLabel = activity.getString(R.string.action_cancel),
            negativeLabel = activity.getString(R.string.parental_password_remove_action),
            onNegative = { confirmRemoval() },
            positiveLabel = activity.getString(R.string.parental_password_change_action),
            onPositive = { confirmChange() }
        )
    }

    fun onAreaClick(area: ProtectedArea) {
        if (!passwordSet) return
        if (areaEnabled[area.key] != true) {
            ParentalControls.setEnabled(activity, area.key, true)
            areaEnabled[area.key] = true
            return
        }
        val name = activity.getString(area.spec.title)
        gate = ParentalGateRequest(
            title = activity.getString(R.string.parental_controls_switch_off_title, name),
            message = activity.getString(R.string.parental_controls_switch_off_message, name),
            positiveLabel = activity.getString(R.string.website_blocker_guard_turn_off_action),
            onConfirm = {
                ParentalControls.setEnabled(activity, area.key, false)
                areaEnabled[area.key] = false
            }
        )
    }

    SettingsScreenScaffold(
        overlay = {
            ConfirmDialogHost(optionsDialog) { optionsDialog = null }
            ParentalGateHost(gate) { gate = null }
            ParentalPasswordSetDialog(setRequest) { setRequest = null }
        }
    ) {
        SettingsGroup(ParentalSettings.PASSWORD_SECTION, bottomSpacing = 8.dp) {
            SettingsRow(
                ParentalSettings.PASSWORD,
                onClick = ::onPasswordClick,
                summary = stringResource(if (passwordSet) R.string.parental_password_summary_on else R.string.parental_password_summary_off)
            )
        }
        Text(
            stringResource(R.string.parental_controls_description),
            color = colors.secondaryText,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp)
        )

        SettingsGroup(ParentalSettings.PROTECTS, bottomSpacing = 8.dp) {
            ParentalSettings.AREAS.forEachIndexed { index, area ->
                if (index > 0) RowDivider(colors.divider)
                SettingsRow(
                    area.spec,
                    onClick = { onAreaClick(area) },
                    enabled = passwordSet,
                    trailing = { OrbitSwitch(checked = passwordSet && areaEnabled[area.key] == true) }
                )
            }
        }
        Text(
            stringResource(if (passwordSet) R.string.parental_controls_areas_hint else R.string.parental_controls_areas_hint_no_password),
            color = colors.secondaryText,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp)
        )
    }
}
