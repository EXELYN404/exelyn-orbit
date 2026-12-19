package ai.exelyn.orbit.ui.listscreen

import ai.exelyn.orbit.ui.OrbitDialogButton
import ai.exelyn.orbit.ui.OrbitDialogFooter
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.exelyn.orbit.ui.OrbitDialog
import ai.exelyn.orbit.ui.theme.LocalOrbitColors

data class ConfirmDialogConfig(
    val title: String,
    val message: String,
    val positiveLabel: String,
    val onPositive: () -> Unit = {},
    val negativeLabel: String? = null,
    val onNegative: () -> Unit = {},
    val neutralLabel: String? = null,
    val onNeutral: () -> Unit = {},
    val cancelable: Boolean = true
)

@Composable
fun ConfirmDialogHost(config: ConfirmDialogConfig?, onDismiss: () -> Unit) {
    if (config == null) return
    val colors = LocalOrbitColors.current
    OrbitDialog(
        title = config.title,
        onDismiss = onDismiss,
        cancelable = config.cancelable,
        footer = {
            OrbitDialogFooter {
                config.neutralLabel?.let { label ->
                    OrbitDialogButton(label) { onDismiss(); config.onNeutral() }
                }
                config.negativeLabel?.let { label ->
                    OrbitDialogButton(label) { onDismiss(); config.onNegative() }
                }
                OrbitDialogButton(config.positiveLabel) { onDismiss(); config.onPositive() }
            }
        }
    ) {
        Text(config.message, color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}
