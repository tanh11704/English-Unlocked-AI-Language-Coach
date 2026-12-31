package com.englishunlocked.learner.application

import com.englishunlocked.identity.api.IdentityQueries
import com.englishunlocked.learner.domain.Interests
import com.englishunlocked.learner.domain.LearnerId
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

interface InterestRepository {
    fun find(id: LearnerId): Interests?

    fun replace(
        id: LearnerId,
        interests: Interests,
    )
}

@Service
class InterestService(
    private val accounts: IdentityQueries,
    private val repository: InterestRepository,
) {
    @Transactional(readOnly = true)
    fun find(id: LearnerId): Interests? {
        if (!accounts.isActive(id.value)) throw InactiveLearner()
        return repository.find(id)
    }

    @Transactional
    fun save(
        id: LearnerId,
        interests: Interests,
    ) {
        if (!accounts.isActive(id.value)) throw InactiveLearner()
        repository.replace(id, interests)
    }
}
