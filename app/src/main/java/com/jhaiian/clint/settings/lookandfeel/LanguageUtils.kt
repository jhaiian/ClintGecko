package com.jhaiian.clint.settings.lookandfeel

import androidx.annotation.StringRes
import com.jhaiian.clint.R
import com.jhaiian.clint.util.LocaleHelper

data class LanguageOption(val tag: String, @StringRes val nameRes: Int)

val languageOptions = listOf(
    LanguageOption(LocaleHelper.LANGUAGE_ENGLISH, R.string.language_name_english),
    LanguageOption(LocaleHelper.LANGUAGE_ARABIC, R.string.language_name_arabic),
    LanguageOption(LocaleHelper.LANGUAGE_CHINESE_SIMPLIFIED, R.string.language_name_chinese_simplified),
    LanguageOption(LocaleHelper.LANGUAGE_CHINESE_TRADITIONAL, R.string.language_name_chinese_traditional),
    LanguageOption(LocaleHelper.LANGUAGE_FILIPINO, R.string.language_name_filipino),
    LanguageOption(LocaleHelper.LANGUAGE_FRENCH, R.string.language_name_french),
    LanguageOption(LocaleHelper.LANGUAGE_GERMAN, R.string.language_name_german),
    LanguageOption(LocaleHelper.LANGUAGE_HINDI, R.string.language_name_hindi),
    LanguageOption(LocaleHelper.LANGUAGE_INDONESIAN, R.string.language_name_indonesian),
    LanguageOption(LocaleHelper.LANGUAGE_PORTUGUESE_BRAZIL, R.string.language_name_portuguese_brazil),
    LanguageOption(LocaleHelper.LANGUAGE_RUSSIAN, R.string.language_name_russian),
    LanguageOption(LocaleHelper.LANGUAGE_SPANISH, R.string.language_name_spanish),
    LanguageOption(LocaleHelper.LANGUAGE_VIETNAMESE, R.string.language_name_vietnamese)
)
