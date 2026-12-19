package ai.exelyn.orbit.browser.dialogs

import ai.exelyn.orbit.ui.OrbitDialogButton
import ai.exelyn.orbit.ui.OrbitDialogFooter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.exelyn.orbit.R
import ai.exelyn.orbit.ui.OrbitDialog
import ai.exelyn.orbit.ui.theme.LocalOrbitColors

class HttpsOnlyRequest(
    val host: String,
    private val onProceed: () -> Unit,
    private val onCancel: () -> Unit
) {
    private var completed = false

    fun proceed() {
        if (completed) return
        completed = true
        onProceed()
    }

    fun cancel() {
        if (completed) return
        completed = true
        onCancel()
    }
}

@Composable
internal fun HttpsOnlyDialog(request: HttpsOnlyRequest, onDismiss: () -> Unit) {
    val colors = LocalOrbitColors.current

    DisposableEffect(request) { onDispose { request.cancel() } }

    OrbitDialog(
        title = stringResource(R.string.https_only_blocked_title),
        onDismiss = { request.cancel(); onDismiss() },
        footer = {
            OrbitDialogFooter {
                TextButton(
                    onClick = { request.proceed(); onDismiss() },
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        stringResource(R.string.https_only_blocked_proceed),
                        color = colors.colorError,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End
                    )
                }
                OrbitDialogButton(stringResource(R.string.action_cancel)) { request.cancel(); onDismiss() }
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.https_only_blocked_message, request.host),
                color = colors.onSurface,
                fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
