package com.englishunlocked.learner.presentation

import com.englishunlocked.contract.api.ReviewSettingsApi
import com.englishunlocked.contract.model.ReviewSettings
import com.englishunlocked.learner.application.ReviewSettingsService
import com.englishunlocked.learner.domain.DesiredRetention
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController

@RestController
class ReviewSettingsController(
    private val service: ReviewSettingsService,
) : ReviewSettingsApi {
    override fun getReviewSettings(): ResponseEntity<ReviewSettings> =
        ResponseEntity.ok(ReviewSettings(service.get(currentLearner()).ratio))

    override fun putReviewSettings(reviewSettings: ReviewSettings): ResponseEntity<ReviewSettings> {
        val target = DesiredRetention.ofRatio(reviewSettings.desiredRetention)
        val saved = service.save(currentLearner(), target)
        return ResponseEntity.ok(ReviewSettings(saved.ratio))
    }
}
