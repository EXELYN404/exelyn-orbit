package ai.exelyn.orbit.ui.theme

import androidx.compose.ui.graphics.Color

internal class Surfaces(val surface: Color, val background: Color, val addressBar: Color)

internal class AccentTones(
    val primary: Color,
    val popupStroke: Color,
    val base: Surfaces,
    val soft: Surfaces,
    val pureAddressBar: Color,
    val pureCard: Color,
    val strong: Surfaces?
)

internal class AccentPalette(private val light: AccentTones, private val dark: AccentTones, val darkButton: Color) {
    fun tones(isLight: Boolean): AccentTones = if (isLight) light else dark
}

private fun tones(
    primary: Long,
    popupStroke: Long,
    surface: Long,
    background: Long,
    addressBar: Long,
    softSurface: Long,
    softBackground: Long,
    softAddressBar: Long,
    pureAddressBar: Long,
    pureCard: Long,
    strong: Surfaces? = null
) = AccentTones(
    primary = Color(primary),
    popupStroke = Color(popupStroke),
    base = Surfaces(Color(surface), Color(background), Color(addressBar)),
    soft = Surfaces(Color(softSurface), Color(softBackground), Color(softAddressBar)),
    pureAddressBar = Color(pureAddressBar),
    pureCard = Color(pureCard),
    strong = strong
)

internal const val DEFAULT_ACCENT = "obsidian"
internal const val MATERIAL_YOU_ACCENT = "material_you"

private val OBSIDIAN = AccentPalette(
    light = tones(
        0xFFE4E4E7, 0x14FFFFFF, 0xFF111114, 0xFF09090B, 0xFF111114,
        0xFF111114, 0xFF09090B, 0xFF111114, 0xFF09090B, 0xFF111114,
        strong = Surfaces(Color(0xFF16161A), Color(0xFF09090B), Color(0xFF111114))
    ),
    dark = tones(
        0xFFE4E4E7, 0x14FFFFFF, 0xFF111114, 0xFF09090B, 0xFF111114,
        0xFF111114, 0xFF09090B, 0xFF111114, 0xFF09090B, 0xFF111114,
        strong = Surfaces(Color(0xFF16161A), Color(0xFF09090B), Color(0xFF111114))
    ),
    darkButton = Color(0xFF27272A)
)

internal val ACCENT_PALETTES: Map<String, AccentPalette> = mapOf("obsidian" to OBSIDIAN)

fun isBuiltInAccent(accent: String): Boolean = accent in ACCENT_PALETTES
