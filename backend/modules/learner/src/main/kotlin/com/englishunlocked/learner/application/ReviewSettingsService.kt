package com.englishunlocked.learner.application

import com.englishunlocked.identity.api.IdentityQueries
import com.englishunlocked.learner.api.ReviewSettingsQueries
import com.englishunlocked.learner.domain.DesiredRetention
import com.englishunlocked.learner.domain.LearnerId
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

interface ReviewSettingsRepository {
    fun find(id: LearnerId): DesiredRetention?

    fun save(
        id: LearnerId,
        retention: DesiredRetention,
    )
}

@Service
class ReviewSettingsService(
    private val accounts: IdentityQueries,
    private val repository: ReviewSettingsRepository,
) : ReviewSettingsQueries {
    @Transactional(readOnly = true)
    fun get(id: LearnerId): DesiredRetention {
        requireActive(id)
        return repository.find(id) ?: DesiredRetention.DEFAULT
    }

    @Transactional
    fun save(
        id: LearnerId,
        retention: DesiredRetention,
    ): DesiredRetention {
        requireActive(id)
        repository.save(id, retention)
        return retention
    }

    @Transactional(readOnly = true)
    override fun desiredRetention(learnerId: UUID): Double =
        (repository.find(LearnerId(learnerId)) ?: DesiredRetention.DEFAULT).ratio

    private fun requireActive(id: LearnerId) {
        if (!accounts.isActive(id.value)) throw InactiveLearner()
    }
}
