package com.jhaiian.clint.browser

import androidx.annotation.StringRes
import com.jhaiian.clint.R

enum class BuiltInSearchEngine(
    val key: String,
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    val homeUrl: String,
    private val queryPrefix: String
) {
    DUCKDUCKGO("duckduckgo", R.string.engine_duckduckgo, R.string.engine_duckduckgo_desc, "https://duckduckgo.com", "https://duckduckgo.com/?q="),
    BRAVE("brave", R.string.engine_brave, R.string.engine_brave_desc, "https://search.brave.com", "https://search.brave.com/search?q="),
    ECOSIA("ecosia", R.string.engine_ecosia, R.string.engine_ecosia_desc, "https://www.ecosia.org", "https://www.ecosia.org/search?q="),
    GOOGLE("google", R.string.engine_google, R.string.engine_google_desc, "https://www.google.com", "https://www.google.com/search?q=");

    val isDefault: Boolean get() = key == DefaultSearchEngine

    fun queryUrl(encodedQuery: String): String = queryPrefix + encodedQuery

    companion object {
        val DEFAULT: BuiltInSearchEngine get() = DUCKDUCKGO

        fun of(key: String): BuiltInSearchEngine? = entries.firstOrNull { it.key == key }
    }
}
