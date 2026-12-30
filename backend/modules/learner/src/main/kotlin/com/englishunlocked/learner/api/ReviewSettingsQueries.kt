package com.englishunlocked.learner.api

import java.util.UUID

interface ReviewSettingsQueries {
    fun desiredRetention(learnerId: UUID): Double
}
