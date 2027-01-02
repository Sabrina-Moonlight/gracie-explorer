package com.gracie.explorer.screen.main.tab.files.search

import com.gracie.explorer.screen.main.tab.files.holder.ContentHolder

data class SearchResult(
    val file: ContentHolder,
    val matchType: MatchType,
    val lineNumber: Int? = null,
    val matchedLine: String? = null
) {
    enum class MatchType {
        FILENAME, EXTENSION, CONTENT
    }
}