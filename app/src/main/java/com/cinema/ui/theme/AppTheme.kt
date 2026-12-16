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

/** The selectable looks. The three templates give colours and mood; the structure of the app stays the same. */
private val midnight = Palette(
    id = "midnight", name = "نیمه‌شب (پیش‌فرض)", description = "مشکی سینمایی با بنفش و فیروزه‌ای", isLight = false,
    background = Color(0xFF07080D), backgroundAlt = Color(0xFF0C0E17), surface = Color(0xFF11131D),
    card = Color(0xFF171A27), elevated = Color(0xFF1F2332),
    primary = Color(0xFF7B61FF), primaryLight = Color(0xFFA796FF), primaryDeep = Color(0xFF5A3FE0),
    secondary = Color(0xFF38D9E8), gold = Color(0xFFF6C768), onPrimary = Color(0xFFFFFFFF),
    text = Color(0xFFF3F4FA), muted = Color(0xFFB4B9CE), hint = Color(0xFF8189A6),
    green = Color(0xFF3DD68C), red = Color(0xFFFF5A5F), warning = Color(0xFFFFA94D),
    border = Color(0x26FFFFFF), overlay = Color(0xCC07080D),
    fillSubtle = v(0x0FFFFFFF, 0x08FFFFFF), fillNormal = v(0x1CFFFFFF, 0x0EFFFFFF), fillElevated = v(0x2AFFFFFF, 0x14FFFFFF),
    fillOnImage = v(0x9907080D, 0xB307080D), fillOverlay = v(0xF51C2030, 0xF5121521),
    borderBrush = v(0x47FFFFFF, 0x10FFFFFF), selectedBorder = v(0xAAC9BFFF, 0x407B61FF)
)

/** templatemo 601 "Chain Summit": near-black with neon cyan and magenta. */
private val chainSummit = Palette(
    id = "chain", name = "چین‌سامیت", description = "نئون سایبر: فیروزه‌ای و سرخابی روی مشکی", isLight = false,
    background = Color(0xFF0A0A0F), backgroundAlt = Color(0xFF050508), surface = Color(0xFF0F0F18),
    card = Color(0xFF14141F), elevated = Color(0xFF1B1B2B),
    primary = Color(0xFF00E5F0), primaryLight = Color(0xFF7DFBFF), primaryDeep = Color(0xFF00A9B8),
    secondary = Color(0xFFFF00FF), gold = Color(0xFF00FF88), onPrimary = Color(0xFF001417),
    text = Color(0xFFFFFFFF), muted = Color(0xFFC3C6D4), hint = Color(0xFF7C8294),
    green = Color(0xFF00FF88), red = Color(0xFFFF4D6D), warning = Color(0xFFFFB347),
    border = Color(0x3300FFFF), overlay = Color(0xCC050508),
    fillSubtle = v(0x0F00FFFF, 0x06FF00FF), fillNormal = v(0x1A00FFFF, 0x0AFF00FF), fillElevated = v(0x2800FFFF, 0x12FF00FF),
    fillOnImage = v(0x99050508, 0xB3050508), fillOverlay = v(0xF5141428, 0xF50A0A14),
    borderBrush = v(0x5500FFFF, 0x20FF00FF), selectedBorder = v(0xAA7DFBFF, 0x4000A9B8)
)

/** templatemo 603 "Nexaverse": deep navy glass with violet, cyan and magenta glow. */
private val nexaverse = Palette(
    id = "nexa", name = "نکساورس", description = "شیشه‌ی کیهانی: بنفش، فیروزه‌ای و سرخابی", isLight = false,
    background = Color(0xFF0A0A12), backgroundAlt = Color(0xFF12121F), surface = Color(0xFF12121F),
    card = Color(0xFF1A1A2E), elevated = Color(0xFF23233D),
    primary = Color(0xFF9D4EDD), primaryLight = Color(0xFFC77DFF), primaryDeep = Color(0xFF7B2CBF),
    secondary = Color(0xFF00F0FF), gold = Color(0xFFFFC857), onPrimary = Color(0xFFFFFFFF),
    text = Color(0xFFFFFFFF), muted = Color(0xFFC0C0D8), hint = Color(0xFF8585A6),
    green = Color(0xFF3DDC97), red = Color(0xFFFF4F9A), warning = Color(0xFFFFA94D),
    border = Color(0x14FFFFFF), overlay = Color(0xCC0A0A12),
    fillSubtle = v(0x08FFFFFF, 0x04FFFFFF), fillNormal = v(0x10FFFFFF, 0x08FFFFFF), fillElevated = v(0x1AFFFFFF, 0x0DFFFFFF),
    fillOnImage = v(0x990A0A12, 0xB30A0A12), fillOverlay = v(0xF51A1A2E, 0xF512121F),
    borderBrush = v(0x30FFFFFF, 0x10FF00D4), selectedBorder = v(0xAAC77DFF, 0x409D4EDD)
)

/** templatemo 633 "Celadon": the one light theme. Soft blue-grey canvas, jade and coral. */
private val celadon = Palette(
    id = "celadon", name = "سلادون (روشن)", description = "روشن و نرم: سبز یشمی و مرجانی", isLight = true,
    background = Color(0xFFE8EDF7), backgroundAlt = Color(0xFFDCE4F3), surface = Color(0xFFF3F6FD),
    card = Color(0xFFF3F6FD), elevated = Color(0xFFFDFEFF),
    primary = Color(0xFF52B492), primaryLight = Color(0xFF2A7A62), primaryDeep = Color(0xFF3E9C7B),
    secondary = Color(0xFFE8735C), gold = Color(0xFFD9962B), onPrimary = Color(0xFF0E3A2D),
    text = Color(0xFF232D3C), muted = Color(0xFF55637A), hint = Color(0xFF7F8CA2),
    green = Color(0xFF2A7A62), red = Color(0xFFD6453D), warning = Color(0xFFD9822B),
    border = Color(0x17232D3C), overlay = Color(0xCCE8EDF7),
    fillSubtle = v(0x66FFFFFF, 0x4DFFFFFF), fillNormal = v(0xB3FFFFFF, 0x8CFFFFFF), fillElevated = v(0xE6FFFFFF, 0xCCFFFFFF),
    fillOnImage = v(0xD9F3F6FD, 0xE6EAF0FA), fillOverlay = v(0xFAF3F6FD, 0xFAEAF0FA),
    borderBrush = v(0xCCFFFFFF, 0x1F232D3C), selectedBorder = v(0xCC52B492, 0x802A7A62)
)

/** The active look. Reading [palette] inside a composable makes it recompose when the theme changes. */
object AppTheme {
    val all: List<Palette> = listOf(midnight, chainSummit, nexaverse, celadon)

    private const val FILE = "cinema_prefs"
    private const val KEY = "theme_id"

    var selectedId by mutableStateOf(midnight.id)
        private set

    /** The video player is always dark, even when a light theme is selected. */
    var forceDark by mutableStateOf(false)

    val palette: Palette
        get() {
            val p = all.firstOrNull { it.id == selectedId } ?: midnight
            return if (forceDark && p.isLight) midnight else p
        }

    fun load(context: Context) {
        selectedId = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, midnight.id) ?: midnight.id
    }

    fun select(context: Context, id: String) {
        if (all.none { it.id == id }) return
        selectedId = id
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, id).apply()
    }
}
