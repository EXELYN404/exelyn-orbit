package ai.exelyn.orbit.settings.update
import ai.exelyn.orbit.ui.OrbitDialogButton
import ai.exelyn.orbit.ui.OrbitDialogFooter
import ai.exelyn.orbit.settings.common.SettingsGroup

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import ai.exelyn.orbit.ui.OrbitSwitch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.exelyn.orbit.R
import ai.exelyn.orbit.settings.common.RowDivider
import ai.exelyn.orbit.ui.OrbitDialog
import ai.exelyn.orbit.settings.common.SettingsRow
import ai.exelyn.orbit.settings.common.SettingsScreenScaffold
import ai.exelyn.orbit.ui.theme.LocalOrbitColors

@Composable
private fun BetaEnrolConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = LocalOrbitColors.current
    OrbitDialog(
        title = stringResource(R.string.beta_enrol_title),
        onDismiss = onDismiss,
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.action_cancel), color = colors.secondaryText, onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                OrbitDialogButton(stringResource(R.string.beta_enrol_confirm), onClick = onConfirm)
            }
        }
    ) {
        Text(
            stringResource(R.string.beta_enrol_message),
            color = colors.onSurface,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun UpdateSettingsScreen(
    state: UpdateSettingsUiState,
    onCheckOnLaunchClick: () -> Unit,
    onSkipOnMeteredClick: () -> Unit,
    onCheckForUpdatesClick: () -> Unit,
    onViewChangelogClick: () -> Unit,
    onBetaChannelClick: () -> Unit,
    onBetaConfirm: () -> Unit
) {
    val colors = LocalOrbitColors.current

    SettingsScreenScaffold(
        overlay = {
            if (state.betaConfirmDialogOpen) {
                BetaEnrolConfirmDialog(
                    onConfirm = onBetaConfirm,
                    onDismiss = { state.betaConfirmDialogOpen = false }
                )
            }
        }
    ) {
        SettingsGroup(UpdateSettings.UPDATES) {
            SettingsRow(
                UpdateSettings.CHECK_ON_LAUNCH,
                onClick = onCheckOnLaunchClick,
                trailing = { OrbitSwitch(checked = state.checkOnLaunch) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                UpdateSettings.SKIP_ON_METERED,
                onClick = onSkipOnMeteredClick,
                enabled = state.checkOnLaunch,
                trailing = { OrbitSwitch(checked = state.skipOnMetered) }
            )
            RowDivider(colors.divider)
            SettingsRow(UpdateSettings.CHECK_FOR_UPDATES, onClick = onCheckForUpdatesClick)
            RowDivider(colors.divider)
            SettingsRow(UpdateSettings.VIEW_CHANGELOG, onClick = onViewChangelogClick)
        }

        SettingsGroup(UpdateSettings.CHANNEL) {
            SettingsRow(
                UpdateSettings.BETA_CHANNEL,
                onClick = onBetaChannelClick,
                trailing = { OrbitSwitch(checked = state.betaChannel) }
            )
        }
    }
}
