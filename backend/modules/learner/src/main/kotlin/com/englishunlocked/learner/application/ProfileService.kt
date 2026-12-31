package com.englishunlocked.learner.application

import com.englishunlocked.identity.api.IdentityQueries
import com.englishunlocked.learner.api.CoachingPreferences
import com.englishunlocked.learner.api.CoachingPreferencesQueries
import com.englishunlocked.learner.domain.LearnerId
import com.englishunlocked.learner.domain.Profile
import com.englishunlocked.platform.error.UnauthorizedException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

interface ProfileRepository {
    fun coachingPreferences(id: LearnerId): CoachingPreferences?

    fun find(id: LearnerId): Profile?

    fun save(
        id: LearnerId,
        profile: Profile,
    )
}

class InactiveLearner : UnauthorizedException("UNAUTHENTICATED", "Bạn cần đăng nhập để tiếp tục.")

@Service
class ProfileService(
    private val accounts: IdentityQueries,
    private val profiles: ProfileRepository,
) : CoachingPreferencesQueries {
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    override fun coachingPreferences(learnerId: UUID): CoachingPreferences? {
        val id = LearnerId(learnerId)
        requireActive(id)
        return profiles.coachingPreferences(id)
    }

    // Đọc hồ sơ và tập mục tiêu từ cùng một snapshot.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun find(id: LearnerId): Profile? {
        requireActive(id)
        return profiles.find(id)
    }

    @Transactional
    fun save(
        id: LearnerId,
        profile: Profile,
    ): Profile {
        requireActive(id)
        profiles.save(id, profile)
        return checkNotNull(profiles.find(id))
    }

    private fun requireActive(id: LearnerId) {
        if (!accounts.isActive(id.value)) throw InactiveLearner()
    }
}
