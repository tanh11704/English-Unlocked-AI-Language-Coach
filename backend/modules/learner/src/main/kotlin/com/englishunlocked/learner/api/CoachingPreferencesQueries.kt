package com.englishunlocked.learner.api

import java.util.UUID

data class CoachingPreferences(
    val personalityId: String,
    val roastLevel: Int,
)

fun interface CoachingPreferencesQueries {
    fun coachingPreferences(learnerId: UUID): CoachingPreferences?
}
