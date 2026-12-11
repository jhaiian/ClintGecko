package com.jhaiian.clint.blocker.additional

import com.jhaiian.clint.ui.listscreen.SelectionState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class AdditionalWebsitesUiState : SelectionState<Long>() {
    var rules by mutableStateOf(emptyList<AdditionalWebsiteRule>())
    var isEnabled by mutableStateOf(true)
    var isSearchMode by mutableStateOf(false)
    var searchQuery by mutableStateOf("")
    var isAddDialogOpen by mutableStateOf(false)
    var addDialogText by mutableStateOf("")
    var addDialogError by mutableStateOf<String?>(null)
}

fun filterRules(rules: List<AdditionalWebsiteRule>, query: String): List<AdditionalWebsiteRule> {
    if (query.isBlank()) return rules
    return rules.filter { it.host.contains(query, ignoreCase = true) }
}
