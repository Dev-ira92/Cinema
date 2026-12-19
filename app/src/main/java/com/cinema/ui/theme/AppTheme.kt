package com.cinema.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Every colour the app uses, plus the glass fills. One instance per selectable theme. */
class Palette(
    val id: String,
    val name: String,
    val description: String,
    val isLight: Boolean,
    // Backgrounds
    val background: Color, val backgroundAlt: Color, val surface: Color, val card: Color, val elevated: Color,
    // Brand
    val primary: Color, val primaryLight: Color, val primaryDeep: Color, val secondary: Color, val gold: Color,
    val onPrimary: Color,
    // Text
    val text: Color, val muted: Color, val hint: Color,
    // Status
    val green: Color, val red: Color, val warning: Color,
    // Borders / overlays
    val border: Color, val overlay: Color,
    // Glass
    val fillSubtle: Brush, val fillNormal: Brush, val fillElevated: Brush,
    val fillOnImage: Brush, val fillOverlay: Brush,
    val borderBrush: Brush, val selectedBorder: Brush
)

private fun v(top: Long, bottom: Long) = Brush.verticalGradient(listOf(Color(top), Color(bottom)))

/**
 * Cinextma theme (taken from the reference web app: HeroUI palette, dark background #0D0C0F,
 * secondary surface #18181B, blue primary, amber for warnings/gold). Two looks: dark (default) and light.
 */
private val cinextmaDark = Palette(
    id = "cinextma_dark", name = "Cinextma (تیره)", description = "تیره با پس‌زمینه‌ی #0D0C0F و آبی HeroUI", isLight = false,
    background = Color(0xFF0D0C0F), backgroundAlt = Color(0xFF18181B), surface = Color(0xFF18181B),
    card = Color(0xFF27272A), elevated = Color(0xFF3F3F46),
    primary = Color(0xFF338EF7), primaryLight = Color(0xFF66AAF9), primaryDeep = Color(0xFF006FEE),
    secondary = Color(0xFF9353D3), gold = Color(0xFFF5A524), onPrimary = Color(0xFFFFFFFF),
    text = Color(0xFFECEDEE), muted = Color(0xFFA1A1AA), hint = Color(0xFF71717A),
    green = Color(0xFF17C964), red = Color(0xFFF31260), warning = Color(0xFFF5A524),
    border = Color(0x26FFFFFF), overlay = Color(0xCC0D0C0F),
    fillSubtle = v(0x0FFFFFFF, 0x08FFFFFF), fillNormal = v(0x1CFFFFFF, 0x0EFFFFFF), fillElevated = v(0x2AFFFFFF, 0x14FFFFFF),
    fillOnImage = v(0x990D0C0F, 0xB30D0C0F), fillOverlay = v(0xF53F3F46, 0xF527272A),
    borderBrush = v(0x47FFFFFF, 0x10FFFFFF), selectedBorder = v(0xAA338EF7, 0x40338EF7)
)

private val cinextmaLight = Palette(
    id = "cinextma_light", name = "Cinextma (روشن)", description = "روشن با پس‌زمینه‌ی سفید و آبی HeroUI", isLight = true,
    background = Color(0xFFFFFFFF), backgroundAlt = Color(0xFFF4F4F5), surface = Color(0xFFFFFFFF),
    card = Color(0xFFF4F4F5), elevated = Color(0xFFE4E4E7),
    primary = Color(0xFF006FEE), primaryLight = Color(0xFF338EF7), primaryDeep = Color(0xFF005BC4),
    secondary = Color(0xFF7828C8), gold = Color(0xFFF5A524), onPrimary = Color(0xFFFFFFFF),
    text = Color(0xFF11181C), muted = Color(0xFF71717A), hint = Color(0xFFA1A1AA),
    green = Color(0xFF17C964), red = Color(0xFFF31260), warning = Color(0xFFF5A524),
    border = Color(0x1A000000), overlay = Color(0xCCFFFFFF),
    fillSubtle = v(0x66FFFFFF, 0x4DFFFFFF), fillNormal = v(0xB3FFFFFF, 0x8CFFFFFF), fillElevated = v(0xE6FFFFFF, 0xCCFFFFFF),
    fillOnImage = v(0xD9FFFFFF, 0xE6F4F4F5), fillOverlay = v(0xFAFFFFFF, 0xFAF4F4F5),
    borderBrush = v(0xCCFFFFFF, 0x1F000000), selectedBorder = v(0xCC006FEE, 0x80006FEE)
)

/** The active look. Reading [palette] inside a composable makes it recompose when the theme changes. */
object AppTheme {
    val all: List<Palette> = listOf(cinextmaDark, cinextmaLight)

    private const val FILE = "cinema_prefs"
    private const val KEY = "theme_id"

    var selectedId by mutableStateOf(cinextmaDark.id)
        private set

    /** The video player is always dark, even when the light theme is selected. */
    var forceDark by mutableStateOf(false)

    val palette: Palette
        get() {
            val p = all.firstOrNull { it.id == selectedId } ?: cinextmaDark
            return if (forceDark && p.isLight) cinextmaDark else p
        }

    fun load(context: Context) {
        val saved = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, cinextmaDark.id)
        // Older saved ids (midnight, chain, nexa, celadon) fall back to the new default.
        selectedId = saved?.takeIf { id -> all.any { it.id == id } } ?: cinextmaDark.id
    }

    fun select(context: Context, id: String) {
        if (all.none { it.id == id }) return
        selectedId = id
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, id).apply()
    }
}
