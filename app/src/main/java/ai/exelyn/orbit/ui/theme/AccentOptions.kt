package ai.exelyn.orbit.ui.theme

import androidx.annotation.StringRes
import ai.exelyn.orbit.R

class AccentOption(val key: String, @StringRes val titleRes: Int, @StringRes val descRes: Int)

val ACCENT_OPTIONS = listOf(
    AccentOption("obsidian", R.string.accent_obsidian, R.string.accent_obsidian_desc)
)

@StringRes
fun accentTitleRes(accent: String): Int =
    ACCENT_OPTIONS.firstOrNull { it.key == accent }?.titleRes ?: R.string.accent_obsidian
