package com.mylauncher.search

import android.content.SearchRecentSuggestionsProvider
import com.android.launcher3.BuildConfig

class LawnchairRecentSuggestionProvider : SearchRecentSuggestionsProvider() {
    companion object {
        const val AUTHORITY = BuildConfig.APPLICATION_ID + ".search.recent"
        const val MODE = DATABASE_MODE_QUERIES
    }

    init {
        setupSuggestions(AUTHORITY, MODE)
    }
}
