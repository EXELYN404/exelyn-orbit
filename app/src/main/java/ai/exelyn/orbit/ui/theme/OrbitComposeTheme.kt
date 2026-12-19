package ai.exelyn.orbit.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import ai.exelyn.orbit.customtheme.CUSTOM_THEME_REVISION_PREF
import ai.exelyn.orbit.customtheme.isCustomAccent
import ai.exelyn.orbit.customtheme.resolveCustomPalette
import ai.exelyn.orbit.customtheme.toOrbitColors
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.base.OrbitActivity
import ai.exelyn.orbit.ui.LocalSystemBars
import ai.exelyn.orbit.ui.SystemBars
import ai.exelyn.orbit.util.get

data class OrbitColors(
    val background: Color,
    val onSurface: Color,
    val secondaryText: Color,
    val cardBackground: Color,
    val buttonBackground: Color,
    val surfaceVariant: Color,
    val popupBackground: Color,
    val primary: Color,
    val iconTint: Color,
    val divider: Color,
    val popupText: Color,
    val surface: Color,
    val buttonIconTint: Color,
    val popupStroke: Color,
    val popupCheck: Color,
    val onPrimary: Color,
    val colorError: Color,
    val colorErrorContainer: Color,
    val colorOnErrorContainer: Color,
    val buttonTextColor: Color,
    val addressBarColor: Color,
    val isLight: Boolean
)

val LocalOrbitColors = compositionLocalOf<OrbitColors> {
    error("OrbitComposeTheme not applied")
}

private fun OrbitColors(resolved: OrbitResolvedTheme) = OrbitColors(
    background = resolved.background,
    onSurface = resolved.onSurface,
    secondaryText = resolved.secondaryText,
    cardBackground = resolved.cardBackground,
    buttonBackground = resolved.buttonBackground,
    surfaceVariant = resolved.surfaceVariant,
    popupBackground = resolved.popupBackground,
    primary = resolved.primary,
    iconTint = resolved.iconTint,
    divider = resolved.divider,
    popupText = resolved.popupText,
    surface = resolved.surface,
    buttonIconTint = resolved.buttonIconTint,
    popupStroke = resolved.popupStroke,
    popupCheck = resolved.popupCheck,
    onPrimary = resolved.onPrimary,
    colorError = resolved.error,
    colorErrorContainer = resolved.errorContainer,
    colorOnErrorContainer = resolved.onErrorContainer,
    buttonTextColor = resolved.buttonTextColor,
    addressBarColor = resolved.addressBar,
    isLight = resolved.isLight
)

fun resolveOrbitColors(context: Context, isLight: Boolean, accent: String, intensity: SurfaceIntensity): OrbitColors {
    val palette = resolveCustomPalette(context, accent, isLight)
    if (palette != null) return palette.toOrbitColors(isLight)
    val safeAccent = if (isCustomAccent(accent)) DEFAULT_ACCENT else accent
    return OrbitColors(resolveOrbitTheme(context, if (isLight) "light" else "dark", safeAccent, intensity))
}

@Composable
fun rememberAppTheme(): String {
    val context = LocalContext.current
    return remember(context) {
        PreferenceManager.getDefaultSharedPreferences(context)[AppearancePrefs.THEME].trim().lowercase()
    }
}

@Composable
fun OrbitComposeTheme(theme: String = rememberAppTheme(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val isLightTheme = rememberIsLightTheme(theme)
    val resolvedTheme = if (isLightTheme) "light" else "dark"
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val accent = prefs[AppearancePrefs.ACCENT]
    val intensity = prefs[AppearancePrefs.INTENSITY]

    val revision = prefs.getLong(CUSTOM_THEME_REVISION_PREF, 0L)

    val orbitColors = remember(resolvedTheme, accent, intensity, revision) {
        resolveOrbitColors(context, isLightTheme, accent, intensity)
    }

    val isLight = orbitColors.isLight
    val base = if (isLight) lightColorScheme() else darkColorScheme()
    val colorScheme = base.copy(
        primary = orbitColors.primary,
        onPrimary = orbitColors.onPrimary,
        background = orbitColors.background,
        onBackground = orbitColors.onSurface,
        surface = orbitColors.cardBackground,
        onSurface = orbitColors.onSurface,
        surfaceVariant = orbitColors.surfaceVariant,
        onSurfaceVariant = orbitColors.secondaryText,
        error = orbitColors.colorError,
        errorContainer = orbitColors.colorErrorContainer,
        onErrorContainer = orbitColors.colorOnErrorContainer
    )

    val systemBars = (context as? OrbitActivity)?.systemBars ?: remember(context) { SystemBars.read(context) }
    CompositionLocalProvider(LocalOrbitColors provides orbitColors, LocalSystemBars provides systemBars) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}
