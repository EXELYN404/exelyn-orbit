package ai.exelyn.orbit.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ai.exelyn.orbit.ui.listscreen.PopupShape
import ai.exelyn.orbit.ui.theme.LocalOrbitColors

@Composable
fun OrbitDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalOrbitColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        scrollState = scrollState,
        shape = PopupShape,
        containerColor = colors.popupBackground,
        border = BorderStroke(1.dp, colors.popupStroke),
        content = content
    )
}

@Composable
fun OrbitDropdownTextItem(label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label, color = LocalOrbitColors.current.popupText) }, onClick = onClick)
}
