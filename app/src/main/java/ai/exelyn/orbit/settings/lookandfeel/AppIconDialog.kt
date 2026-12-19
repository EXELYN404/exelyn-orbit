package ai.exelyn.orbit.settings.lookandfeel

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.exelyn.orbit.R
import ai.exelyn.orbit.appicon.AppIcon
import ai.exelyn.orbit.settings.common.SettingsPickerOptionBottomSpacing
import ai.exelyn.orbit.settings.common.SettingsPickerOptionContentPadding
import ai.exelyn.orbit.ui.CheckSlot
import ai.exelyn.orbit.ui.OrbitDialog
import ai.exelyn.orbit.ui.SelectableCard
import ai.exelyn.orbit.ui.scrollToSelection
import ai.exelyn.orbit.ui.theme.LocalOrbitColors

private val AppIconShape = RoundedCornerShape(30)

@Composable
fun AppIconPreview(icon: AppIcon, size: Dp, modifier: Modifier = Modifier) {
    val colors = LocalOrbitColors.current
    Box(
        modifier
            .size(size)
            .clip(AppIconShape)
            .background(colorResource(icon.backgroundRes))
            .border(1.dp, colors.divider, AppIconShape)
    ) {
        Image(
            painter = painterResource(icon.foregroundRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().scale(1.5f)
        )
    }
}

@Composable
fun AppIconDialog(current: AppIcon, onSelect: (AppIcon) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalOrbitColors.current
    val scrollState = rememberScrollState()
    OrbitDialog(title = stringResource(R.string.pref_app_icon_title), onDismiss = onDismiss, scrollState = scrollState) {
        Text(
            stringResource(R.string.app_icon_dialog_note),
            color = colors.secondaryText,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
        )
        AppIcon.entries.forEach { icon ->
            val selected = current == icon
            SelectableCard(
                selected = selected, onClick = { onSelect(icon) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, selected)
            ) {
                AppIconPreview(icon, 44.dp)
                Text(
                    stringResource(icon.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)
                )
                CheckSlot(selected, colors.primary)
            }
        }
    }
}
