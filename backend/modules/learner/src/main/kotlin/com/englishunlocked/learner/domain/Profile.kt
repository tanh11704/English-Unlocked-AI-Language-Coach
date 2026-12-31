package com.englishunlocked.learner.domain

import com.englishunlocked.platform.error.InvalidRequestException
import java.util.UUID

@JvmInline
value class LearnerId(
    val value: UUID,
)

enum class Personality {
    FRIENDLY_MENTOR,
    SARCASTIC_FRIEND,
    SENIOR_DEVELOPER,
    STRICT_TEACHER,
    HR_RECRUITER,
    TECHNICAL_LEAD,
    CHILL_BUDDY,
    IELTS_EXAMINER,
}

data class Profile(
    val goals: Set<String>,
    val dailyMinutes: Int,
    val sourceLanguage: String,
    val targetLanguage: String,
    val locale: String,
    val profession: String?,
    val techStack: List<String>?,
    val personalityId: String? = null,
    val roastLevel: Int? = null,
) {
    init {
        if (personalityId != null && Personality.entries.none { it.name == personalityId }) {
            throw InvalidRequestException()
        }
        if (roastLevel != null && roastLevel !in 0..MAX_ROAST_LEVEL) throw InvalidRequestException()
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
        const val MAX_ROAST_LEVEL = 3
        const val MIN_MINUTES = 5
        const val MAX_MINUTES = 240
    }
}
