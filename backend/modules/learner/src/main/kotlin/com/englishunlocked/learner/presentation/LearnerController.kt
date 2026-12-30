package com.englishunlocked.learner.presentation

import com.englishunlocked.contract.api.LearnerApi
import com.englishunlocked.contract.model.LearnerProfile
import com.englishunlocked.learner.application.ProfileService
import com.englishunlocked.learner.domain.Profile
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController

@RestController
class LearnerController(
    private val service: ProfileService,
) : LearnerApi {
    override fun getLearnerProfile(): ResponseEntity<LearnerProfile> {
        val profile = service.find(currentLearner()) ?: return ResponseEntity.noContent().build()
        return ResponseEntity.ok(
            with(profile) {
                LearnerProfile(goals, dailyMinutes, sourceLanguage, targetLanguage, locale, profession, techStack)
            },
        )
    }

    override fun putLearnerProfile(learnerProfile: LearnerProfile): ResponseEntity<LearnerProfile> {
        val profile =
            with(learnerProfile) {
                Profile(goals, dailyMinutes, sourceLanguage, targetLanguage, locale, profession, techStack)
            }
        service.save(currentLearner(), profile)
        return ResponseEntity.ok(learnerProfile)
    }
}
