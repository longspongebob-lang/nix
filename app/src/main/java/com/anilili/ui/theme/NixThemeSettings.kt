package com.anilili.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NixSurfaceMode(val label: String, val bg: Color, val elevated: Color, val border: Color) {
    CINEMATIC_CHARCOAL(
        label = "Cinematic Charcoal",
        bg = Color(0xFF0A0B0E),
        elevated = Color(0xFF14161C),
        border = Color(0xFF222530),
    ),
    OLED_BLACK(
        label = "OLED Black",
        bg = Color(0xFF000000),
        elevated = Color(0xFF0D0D0F),
        border = Color(0xFF16161A),
    ),
}

enum class NixAccentPreset(val label: String, val hex: String, val color: Color) {
    PURE_WHITE("Pure White", "#FFFFFF", Color(0xFFFFFFFF)),
    CRIMSON("Crimson", "#E50914", Color(0xFFE50914)),
    ELECTRIC_BLUE("Electric Blue", "#2979FF", Color(0xFF2979FF)),
    AMETHYST_VIOLET("Amethyst Violet", "#9D4EDD", Color(0xFF9D4EDD)),
    EMERALD("Emerald", "#10B981", Color(0xFF10B981)),
    SUNSET_AMBER("Sunset Amber", "#F59E0B", Color(0xFFF59E0B)),
}

@Immutable
data class NixThemeState(
    val surfaceMode: NixSurfaceMode = NixSurfaceMode.CINEMATIC_CHARCOAL,
    val accentHex: String = NixAccentPreset.ELECTRIC_BLUE.hex,
) {
    val surfaceBg: Color get() = surfaceMode.bg
    val elevatedCard: Color get() = surfaceMode.elevated
    val subtleBorder: Color get() = surfaceMode.border
    val accentColor: Color get() = parseHexColor(accentHex) ?: NixAccentPreset.ELECTRIC_BLUE.color
    val onAccentColor: Color
        get() = if (accentColor.luminance() > 0.55f) Color(0xFF0B0C10) else Color.White
}

val LocalNixTheme = staticCompositionLocalOf { NixThemeState() }

object NixThemeManager {
    private const val PREFS_NAME = "nix_theme_prefs"
    private const val KEY_SURFACE_MODE = "surface_mode"
    private const val KEY_ACCENT_HEX = "accent_hex"

    private var prefs: SharedPreferences? = null
    private val _state = MutableStateFlow(NixThemeState())
    val state: StateFlow<NixThemeState> = _state.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        val modeName = sp.getString(KEY_SURFACE_MODE, NixSurfaceMode.CINEMATIC_CHARCOAL.name)
        val mode = NixSurfaceMode.entries.firstOrNull { it.name == modeName }
            ?: NixSurfaceMode.CINEMATIC_CHARCOAL
        val hex = sp.getString(KEY_ACCENT_HEX, NixAccentPreset.ELECTRIC_BLUE.hex)
            ?: NixAccentPreset.ELECTRIC_BLUE.hex
        _state.value = NixThemeState(surfaceMode = mode, accentHex = hex)
    }

    fun setSurfaceMode(mode: NixSurfaceMode) {
        _state.value = _state.value.copy(surfaceMode = mode)
        prefs?.edit()?.putString(KEY_SURFACE_MODE, mode.name)?.apply()
    }

    fun setAccentHex(hex: String) {
        val normalized = normalizeHex(hex) ?: return
        _state.value = _state.value.copy(accentHex = normalized)
        prefs?.edit()?.putString(KEY_ACCENT_HEX, normalized)?.apply()
    }
}

fun normalizeHex(input: String): String? {
    val cleaned = input.trim().removePrefix("#").uppercase()
    if (cleaned.length != 6 || !cleaned.all { it in '0'..'9' || it in 'A'..'F' }) return null
    return "#$cleaned"
}

fun parseHexColor(hex: String): Color? {
    val norm = normalizeHex(hex) ?: return null
    return runCatching {
        Color(android.graphics.Color.parseColor(norm))
    }.getOrNull()
}
