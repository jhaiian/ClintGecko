package com.jhaiian.clint.settings.translations

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.SmartButton
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object TranslationSettings {
    val OFFER = SettingSpec(R.string.translation_offer_title, Icons.Filled.Translate, R.string.translation_offer_summary)
    val BUTTON = SettingSpec(R.string.translation_button_title, Icons.Filled.SmartButton, R.string.translation_button_summary)
    val LANGUAGE_PREFERENCES = SettingSpec(R.string.translation_language_preferences_title, Icons.Filled.Tune, R.string.translation_language_preferences_summary)
    val NEVER_SITES = SettingSpec(R.string.translation_never_sites_title, Icons.Filled.Block)
    val DELETE_ALL = SettingSpec(R.string.translation_delete_all_title, Icons.Filled.DeleteSweep, R.string.translation_delete_all_summary)

    val GENERAL = SettingsGroupSpec(R.string.translation_section_general, OFFER, BUTTON)
    val AUTOMATIC = SettingsGroupSpec(R.string.translation_section_automatic, LANGUAGE_PREFERENCES, NEVER_SITES)
    val LANGUAGES = SettingsGroupSpec(R.string.translation_section_languages, DELETE_ALL)

    val groups = listOf(GENERAL, AUTOMATIC, LANGUAGES)
}
