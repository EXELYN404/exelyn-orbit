package ai.exelyn.orbit.ui

import androidx.compose.runtime.Composable

interface OverlayHostActivity {
    var overlayContent: (@Composable () -> Unit)?
}
