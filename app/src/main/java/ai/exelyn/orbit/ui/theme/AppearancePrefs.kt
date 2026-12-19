package ai.exelyn.orbit.ui.theme

import ai.exelyn.orbit.util.EnumPref
import ai.exelyn.orbit.util.StringPref

object AppearancePrefs {
    val THEME = StringPref("app_theme", ThemeMode.DARK)
    val ACCENT = StringPref("accent_color", "obsidian")
    val INTENSITY = EnumPref("surface_intensity", SurfaceIntensity.NO_TINT, SurfaceIntensity.entries, SurfaceIntensity::key)
}
