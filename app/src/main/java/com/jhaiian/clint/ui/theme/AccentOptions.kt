package com.jhaiian.clint.ui.theme

import androidx.annotation.StringRes
import com.jhaiian.clint.R

class AccentOption(val key: String, @StringRes val titleRes: Int, @StringRes val descRes: Int)

val ACCENT_OPTIONS = listOf(
    AccentOption("material_you", R.string.accent_material_you, R.string.accent_material_you_desc),
    AccentOption("purple", R.string.accent_purple, R.string.accent_purple_desc),
    AccentOption("deep_purple", R.string.accent_deep_purple, R.string.accent_deep_purple_desc),
    AccentOption("royal_purple", R.string.accent_royal_purple, R.string.accent_royal_purple_desc),
    AccentOption("amethyst", R.string.accent_amethyst, R.string.accent_amethyst_desc),
    AccentOption("lavender", R.string.accent_lavender, R.string.accent_lavender_desc),
    AccentOption("plum", R.string.accent_plum, R.string.accent_plum_desc),
    AccentOption("violet", R.string.accent_violet, R.string.accent_violet_desc),
    AccentOption("default", R.string.accent_default, R.string.accent_default_desc),
    AccentOption("charcoal", R.string.accent_charcoal, R.string.accent_charcoal_desc),
    AccentOption("slate", R.string.accent_slate, R.string.accent_slate_desc),
    AccentOption("graphite", R.string.accent_graphite, R.string.accent_graphite_desc),
    AccentOption("obsidian", R.string.accent_obsidian, R.string.accent_obsidian_desc),
    AccentOption("onyx", R.string.accent_onyx, R.string.accent_onyx_desc),
    AccentOption("titanium", R.string.accent_titanium, R.string.accent_titanium_desc),
    AccentOption("indigo", R.string.accent_indigo, R.string.accent_indigo_desc),
    AccentOption("blue", R.string.accent_blue, R.string.accent_blue_desc),
    AccentOption("midnight", R.string.accent_midnight, R.string.accent_midnight_desc),
    AccentOption("cyan", R.string.accent_cyan, R.string.accent_cyan_desc),
    AccentOption("sky", R.string.accent_sky, R.string.accent_sky_desc),
    AccentOption("teal", R.string.accent_teal, R.string.accent_teal_desc),
    AccentOption("azure", R.string.accent_azure, R.string.accent_azure_desc),
    AccentOption("yellow", R.string.accent_yellow, R.string.accent_yellow_desc),
    AccentOption("lemon", R.string.accent_lemon, R.string.accent_lemon_desc),
    AccentOption("gold", R.string.accent_gold, R.string.accent_gold_desc),
    AccentOption("amber", R.string.accent_amber, R.string.accent_amber_desc),
    AccentOption("sand", R.string.accent_sand, R.string.accent_sand_desc),
    AccentOption("sepia", R.string.accent_sepia, R.string.accent_sepia_desc),
    AccentOption("mustard", R.string.accent_mustard, R.string.accent_mustard_desc),
    AccentOption("red", R.string.accent_red, R.string.accent_red_desc),
    AccentOption("crimson", R.string.accent_crimson, R.string.accent_crimson_desc),
    AccentOption("ruby", R.string.accent_ruby, R.string.accent_ruby_desc),
    AccentOption("pink", R.string.accent_pink, R.string.accent_pink_desc),
    AccentOption("coral", R.string.accent_coral, R.string.accent_coral_desc),
    AccentOption("burgundy", R.string.accent_burgundy, R.string.accent_burgundy_desc),
    AccentOption("scarlet", R.string.accent_scarlet, R.string.accent_scarlet_desc),
    AccentOption("orange", R.string.accent_orange, R.string.accent_orange_desc),
    AccentOption("deep_orange", R.string.accent_deep_orange, R.string.accent_deep_orange_desc),
    AccentOption("tangerine", R.string.accent_tangerine, R.string.accent_tangerine_desc),
    AccentOption("apricot", R.string.accent_apricot, R.string.accent_apricot_desc),
    AccentOption("copper", R.string.accent_copper, R.string.accent_copper_desc),
    AccentOption("peach", R.string.accent_peach, R.string.accent_peach_desc),
    AccentOption("terracotta", R.string.accent_terracotta, R.string.accent_terracotta_desc),
    AccentOption("green", R.string.accent_green, R.string.accent_green_desc),
    AccentOption("emerald", R.string.accent_emerald, R.string.accent_emerald_desc),
    AccentOption("mint", R.string.accent_mint, R.string.accent_mint_desc),
    AccentOption("forest", R.string.accent_forest, R.string.accent_forest_desc),
    AccentOption("sage", R.string.accent_sage, R.string.accent_sage_desc),
    AccentOption("lime", R.string.accent_lime, R.string.accent_lime_desc),
    AccentOption("olive", R.string.accent_olive, R.string.accent_olive_desc)
)

@StringRes
fun accentTitleRes(accent: String): Int =
    ACCENT_OPTIONS.firstOrNull { it.key == accent }?.titleRes ?: R.string.accent_default
