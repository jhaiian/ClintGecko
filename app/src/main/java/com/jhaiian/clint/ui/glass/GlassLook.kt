package com.jhaiian.clint.ui.glass

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.preference.PreferenceManager
import com.jhaiian.clint.util.BoolPref
import com.jhaiian.clint.util.EnumPref
import com.jhaiian.clint.util.IntPref
import com.jhaiian.clint.util.get
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class GlassLevel(val key: String) {
    FROSTED("frosted"),
    GLOSSY("glossy"),
    LIQUID("liquid")
}

enum class GlassSurface(key: String, default: Boolean) {
    ADDRESS_BAR("address_bar", true),
    TOP_BARS("top_bars", true),
    FLOATING_BARS("floating_bars", true),
    DIALOGS("dialogs", true),
    VIDEO_CONTROLS("video_controls", true),
    HOMEPAGE("homepage", true),
    LIST_CARDS("list_cards", false),
    SETTINGS_CARDS("settings_cards", false);

    val pref = BoolPref("glass_on_$key", default)
}

object GlassPrefs {
    val ENABLED = BoolPref("glass_enabled", false)
    val LEVEL = EnumPref("glass_level", GlassLevel.GLOSSY, GlassLevel.entries, GlassLevel::key)
    val BLUR = IntPref("glass_blur", 16)
    val TINT = IntPref("glass_tint", 45)
    val HIGHLIGHT = IntPref("glass_highlight", 60)
    val SHADOW = IntPref("glass_shadow", 35)
    val REFRACTION = IntPref("glass_refraction", 50)
    val DEPTH = BoolPref("glass_depth", true)
    val FRINGE = BoolPref("glass_fringe", false)
    val AMBIENT = BoolPref("glass_ambient", true)
    val AMBIENT_STRENGTH = IntPref("glass_ambient_strength", 60)
    val SAVER = BoolPref("glass_saver", true)

    const val MAX_BLUR = 40
    const val MAX_PERCENT = 100
}

@Immutable
data class GlassLook(
    val enabled: Boolean = GlassPrefs.ENABLED.default,
    val level: GlassLevel = GlassPrefs.LEVEL.default,
    val surfaces: Set<GlassSurface> = GlassSurface.entries.filter { it.pref.default }.toSet(),
    val blur: Int = GlassPrefs.BLUR.default,
    val tint: Int = GlassPrefs.TINT.default,
    val highlight: Int = GlassPrefs.HIGHLIGHT.default,
    val shadow: Int = GlassPrefs.SHADOW.default,
    val refraction: Int = GlassPrefs.REFRACTION.default,
    val depth: Boolean = GlassPrefs.DEPTH.default,
    val fringe: Boolean = GlassPrefs.FRINGE.default,
    val ambient: Boolean = GlassPrefs.AMBIENT.default,
    val ambientStrength: Int = GlassPrefs.AMBIENT_STRENGTH.default,
    val saver: Boolean = GlassPrefs.SAVER.default
)

object GlassLookStore {
    private var current: MutableStateFlow<GlassLook>? = null

    fun look(context: Context): StateFlow<GlassLook> = state(context)

    fun update(context: Context, look: GlassLook) {
        state(context).value = look
        write(PreferenceManager.getDefaultSharedPreferences(context), look)
    }

    @Synchronized
    private fun state(context: Context): MutableStateFlow<GlassLook> =
        current ?: MutableStateFlow(read(PreferenceManager.getDefaultSharedPreferences(context))).also { current = it }

    private fun read(prefs: SharedPreferences): GlassLook {
        fun percent(pref: IntPref) = prefs[pref].coerceIn(0, GlassPrefs.MAX_PERCENT)
        return GlassLook(
            enabled = prefs[GlassPrefs.ENABLED],
            level = prefs[GlassPrefs.LEVEL],
            surfaces = GlassSurface.entries.filter { prefs[it.pref] }.toSet(),
            blur = prefs[GlassPrefs.BLUR].coerceIn(0, GlassPrefs.MAX_BLUR),
            tint = percent(GlassPrefs.TINT),
            highlight = percent(GlassPrefs.HIGHLIGHT),
            shadow = percent(GlassPrefs.SHADOW),
            refraction = percent(GlassPrefs.REFRACTION),
            depth = prefs[GlassPrefs.DEPTH],
            fringe = prefs[GlassPrefs.FRINGE],
            ambient = prefs[GlassPrefs.AMBIENT],
            ambientStrength = percent(GlassPrefs.AMBIENT_STRENGTH),
            saver = prefs[GlassPrefs.SAVER]
        )
    }

    private fun write(prefs: SharedPreferences, look: GlassLook) {
        val editor = prefs.edit()
        editor.putBoolean(GlassPrefs.ENABLED.key, look.enabled)
        editor.putString(GlassPrefs.LEVEL.key, GlassPrefs.LEVEL.encode(look.level))
        GlassSurface.entries.forEach { editor.putBoolean(it.pref.key, it in look.surfaces) }
        editor.putInt(GlassPrefs.BLUR.key, look.blur)
        editor.putInt(GlassPrefs.TINT.key, look.tint)
        editor.putInt(GlassPrefs.HIGHLIGHT.key, look.highlight)
        editor.putInt(GlassPrefs.SHADOW.key, look.shadow)
        editor.putInt(GlassPrefs.REFRACTION.key, look.refraction)
        editor.putBoolean(GlassPrefs.DEPTH.key, look.depth)
        editor.putBoolean(GlassPrefs.FRINGE.key, look.fringe)
        editor.putBoolean(GlassPrefs.AMBIENT.key, look.ambient)
        editor.putInt(GlassPrefs.AMBIENT_STRENGTH.key, look.ambientStrength)
        editor.putBoolean(GlassPrefs.SAVER.key, look.saver)
        editor.apply()
    }
}
