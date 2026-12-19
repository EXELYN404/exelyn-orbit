package ai.exelyn.orbit.settings.browser

import ai.exelyn.orbit.ui.OrbitDialogButton
import ai.exelyn.orbit.ui.OrbitDialogFooter
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.exelyn.orbit.R
import ai.exelyn.orbit.settings.common.SettingsPickerOptionBottomSpacing
import ai.exelyn.orbit.settings.common.SettingsPickerOptionContentPadding
import ai.exelyn.orbit.ui.SelectableCard
import ai.exelyn.orbit.ui.OrbitCheckbox
import ai.exelyn.orbit.ui.OrbitDialog
import ai.exelyn.orbit.ui.OrbitOutlinedTextField
import ai.exelyn.orbit.ui.OrbitRadioButton
import ai.exelyn.orbit.ui.OrbitSlider
import ai.exelyn.orbit.ui.theme.LocalOrbitColors

private const val TITLE_MAX_LENGTH = 24

@Composable
private fun HomepageDialogFooter(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    OrbitDialogFooter {
        OrbitDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
        OrbitDialogButton(stringResource(R.string.action_ok), onClick = onConfirm)
    }
}

@Composable
fun HomepageChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    var selected by remember(current) { mutableStateOf(current) }

    OrbitDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { HomepageDialogFooter(onDismiss) { onConfirm(selected) } }
    ) {
        options.forEach { (key, label) ->
            val sel = selected == key
            SelectableCard(
                selected = sel, onClick = { selected = key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                OrbitRadioButton(selected = sel)
                Text(
                    label, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)
                )
            }
        }
    }
}

@Composable
fun HomepageOrderDialog(
    title: String,
    keys: List<String>,
    enabled: Set<String>?,
    label: @Composable (String) -> String,
    icon: (String) -> ImageVector?,
    onConfirm: (List<String>, Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    var order by remember(keys) { mutableStateOf(keys) }
    var checked by remember(enabled) { mutableStateOf(enabled ?: keys.toSet()) }

    fun move(index: Int, delta: Int) {
        val target = index + delta
        if (target !in order.indices) return
        order = order.toMutableList().apply { add(target, removeAt(index)) }
    }

    OrbitDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { HomepageDialogFooter(onDismiss) { onConfirm(order, checked) } }
    ) {
        order.forEachIndexed { index, key ->
            val isChecked = key in checked
            SelectableCard(
                selected = enabled != null && isChecked,
                onClick = { if (enabled != null) checked = if (isChecked) checked - key else checked + key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                if (enabled != null) {
                    OrbitCheckbox(
                        checked = isChecked,
                        onCheckedChange = { checked = if (isChecked) checked - key else checked + key }
                    )
                }
                icon(key)?.let {
                    Icon(imageVector = it, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                }
                Text(
                    label(key), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)
                )
                IconButton(onClick = { move(index, -1) }, enabled = index > 0, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null, tint = colors.iconTint)
                }
                IconButton(onClick = { move(index, 1) }, enabled = index < order.lastIndex, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = colors.iconTint)
                }
            }
        }
    }
}

@Composable
fun HomepageSliderDialog(
    title: String,
    value: Int,
    range: IntRange,
    step: Int,
    valueLabel: @Composable (Int) -> String,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    var current by remember(value) { mutableIntStateOf(value.coerceIn(range.first, range.last)) }

    OrbitDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { HomepageDialogFooter(onDismiss) { onConfirm(current) } }
    ) {
        Text(
            valueLabel(current), color = colors.onSurface, fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )
        OrbitSlider(
            value = current.toFloat(),
            onValueChange = { raw ->
                current = (Math.round(raw / step) * step).coerceIn(range.first, range.last)
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun HomepageConfirmDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    OrbitDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { HomepageDialogFooter(onDismiss, onConfirm) }
    ) {
        Text(message, color = colors.secondaryText, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
    }
}

@Composable
fun HomepageTitleDialog(
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    var text by remember(current) { mutableStateOf(current) }

    OrbitDialog(
        title = stringResource(R.string.homepage_title_text_title),
        onDismiss = onDismiss,
        footer = { HomepageDialogFooter(onDismiss) { onConfirm(text.trim()) } }
    ) {
        OrbitOutlinedTextField(
            value = text,
            onValueChange = { text = it.take(TITLE_MAX_LENGTH) },
            label = { Text(stringResource(R.string.homepage_title_text_hint)) },
            singleLine = true,
            supportingText = {
                Text(stringResource(R.string.homepage_title_text_helper), color = colors.secondaryText, fontSize = 12.sp)
            },
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp)
        )
    }
}
