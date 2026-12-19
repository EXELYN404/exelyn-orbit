package ai.exelyn.orbit.widget

import android.content.Context
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.ui.theme.AppearancePrefs
import ai.exelyn.orbit.ui.theme.ThemeMode
import ai.exelyn.orbit.ui.theme.resolveOrbitColors
import ai.exelyn.orbit.util.get

internal class WidgetPalette(
    val background: ColorProvider,
    val text: ColorProvider,
    val secondaryText: ColorProvider,
    val field: ColorProvider,
    val icon: ColorProvider,
    val accent: ColorProvider
)

internal fun widgetPalette(context: Context): WidgetPalette {
    val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    val theme = prefs[AppearancePrefs.THEME].trim().lowercase()
    val accent = prefs[AppearancePrefs.ACCENT]
    val intensity = prefs[AppearancePrefs.INTENSITY]
    val light = resolveOrbitColors(context, true, accent, intensity)
    val dark = resolveOrbitColors(context, false, accent, intensity)
    val day = if (theme == ThemeMode.DARK) dark else light
    val night = if (theme == ThemeMode.LIGHT) light else dark
    return WidgetPalette(
        background = ColorProvider(day.background, night.background),
        text = ColorProvider(day.onSurface, night.onSurface),
        secondaryText = ColorProvider(day.secondaryText, night.secondaryText),
        field = ColorProvider(day.addressBarColor, night.addressBarColor),
        icon = ColorProvider(day.iconTint, night.iconTint),
        accent = ColorProvider(day.primary, night.primary)
    )
}
