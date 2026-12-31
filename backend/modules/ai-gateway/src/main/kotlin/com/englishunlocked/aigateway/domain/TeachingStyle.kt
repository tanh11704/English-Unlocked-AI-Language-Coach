package com.englishunlocked.aigateway.domain

internal enum class TeachingStyle {
    FRIENDLY_MENTOR,
    SARCASTIC_FRIEND,
    SENIOR_DEVELOPER,
    STRICT_TEACHER,
    HR_RECRUITER,
    TECHNICAL_LEAD,
    CHILL_BUDDY,
    IELTS_EXAMINER,
    ;

    fun maxJokes(
        level: Int,
        turnsSinceLastJoke: Int,
        clearErrorCount: Int,
    ): Int {
        require(level in 0..MAX_ROAST_LEVEL && turnsSinceLastJoke >= 0 && clearErrorCount >= 0)
        if (this == HR_RECRUITER || this == IELTS_EXAMINER || clearErrorCount == 0) return 0
        return when (level) {
            1 -> if (turnsSinceLastJoke >= LIGHT_INTERVAL) 1 else 0
            2 -> if (turnsSinceLastJoke >= ROAST_INTERVAL) 1 else 0
            MAX_ROAST_LEVEL -> clearErrorCount
            else -> 0
        }
    }

    private companion object {
        const val MAX_ROAST_LEVEL = 3
        const val LIGHT_INTERVAL = 3
        const val ROAST_INTERVAL = 2
    }
}
