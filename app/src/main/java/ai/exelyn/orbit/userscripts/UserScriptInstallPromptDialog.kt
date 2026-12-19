package ai.exelyn.orbit.userscripts

import ai.exelyn.orbit.ui.OrbitDialogButton
import ai.exelyn.orbit.ui.OrbitDialogFooter
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.exelyn.orbit.R
import ai.exelyn.orbit.ui.OrbitDialog
import ai.exelyn.orbit.ui.theme.LocalOrbitColors

data class UserScriptInstallPromptRequest(
    val url: String,
    val scriptName: String? = null,
    val isInstalling: Boolean = false,
    val onConfirm: () -> Unit,
    val onCancel: () -> Unit
)

@Composable
internal fun UserScriptInstallPromptDialog(
    request: UserScriptInstallPromptRequest,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current

    OrbitDialog(
        title = stringResource(R.string.user_script_install_prompt_title),
        cancelable = !request.isInstalling,
        onDismiss = { if (!request.isInstalling) { onDismiss(); request.onCancel() } },
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.user_script_install_prompt_cancel), enabled = !request.isInstalling) { onDismiss(); request.onCancel() }
                if (request.isInstalling) {
                    CircularProgressIndicator(modifier = Modifier.padding(horizontal = 16.dp).size(18.dp), color = colors.primary, strokeWidth = 2.dp)
                } else {
                    OrbitDialogButton(stringResource(R.string.user_script_install_prompt_install)) { request.onConfirm() }
                }
            }
        }
    ) {
        Text(
            stringResource(R.string.user_script_install_prompt_message, request.scriptName ?: request.url),
            color = colors.onSurface,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}
