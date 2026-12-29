package com.englishunlocked.learner.presentation

import com.englishunlocked.contract.api.LearnerApi
import com.englishunlocked.contract.model.LearnerProfile
import com.englishunlocked.learner.application.InactiveLearner
import com.englishunlocked.learner.application.ProfileService
import com.englishunlocked.learner.domain.LearnerId
import com.englishunlocked.learner.domain.Profile
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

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

    private fun currentLearner(): LearnerId {
        val auth =
            SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken ?: throw InactiveLearner()
        return LearnerId(runCatching { UUID.fromString(auth.token.subject) }.getOrNull() ?: throw InactiveLearner())
    }
}
