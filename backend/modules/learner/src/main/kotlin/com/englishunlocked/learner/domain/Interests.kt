package com.englishunlocked.learner.domain

import com.englishunlocked.platform.error.InvalidRequestException

class Interests(
    tags: Set<String>,
    customText: String?,
) {
    val tags = tags.toSortedSet().toSet()
    val customText = customText?.trim()?.takeIf(String::isNotEmpty)

    init {
        if (!allowed.containsAll(this.tags) || (this.tags.size < MIN_TAGS && this.customText == null)) {
            throw InvalidRequestException()
        }
    }

    private companion object {
        const val MIN_TAGS = 3
        val allowed = setOf("tech", "travel", "football", "food", "music")
    }
}
