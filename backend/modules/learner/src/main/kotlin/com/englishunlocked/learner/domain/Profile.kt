package com.englishunlocked.learner.domain

import com.englishunlocked.platform.error.InvalidRequestException
import java.util.UUID

@JvmInline
value class LearnerId(
    val value: UUID,
)

data class Profile(
    val goals: Set<String>,
    val dailyMinutes: Int,
    val sourceLanguage: String,
    val targetLanguage: String,
    val locale: String,
    val profession: String?,
    val techStack: List<String>?,
) {
    init {
        if (goals.isEmpty() || goals.any(String::isBlank) || dailyMinutes !in MIN_MINUTES..MAX_MINUTES) {
            throw InvalidRequestException()
        }
        if (listOf(sourceLanguage, targetLanguage, locale).any(String::isBlank) ||
            techStack.orEmpty().any(String::isBlank)
        ) {
            throw InvalidRequestException()
        }
    }

    private companion object {
        const val MIN_MINUTES = 5
        const val MAX_MINUTES = 240
    }
}
