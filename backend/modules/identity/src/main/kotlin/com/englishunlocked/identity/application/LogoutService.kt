package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.UserId
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Service
class LogoutService(
    private val store: SessionRotation,
    private val issuer: SessionRenewal,
    private val clock: Clock,
) : LogoutUseCase {
    @Transactional
    override fun logout(token: String) {
        store.logout(issuer.digest(token), clock.instant())
    }

    @Transactional
    override fun logoutAll(userId: UserId) {
        store.logoutAll(userId, clock.instant())
    }
}
