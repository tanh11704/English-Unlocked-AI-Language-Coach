package com.englishunlocked.identity.infrastructure.security

import com.englishunlocked.identity.application.VerificationCodeGenerator
import com.englishunlocked.identity.domain.VerificationCode
import org.springframework.stereotype.Component
import java.security.SecureRandom

@Component
class SecureRandomCodeGenerator : VerificationCodeGenerator {
    private val random = SecureRandom()

    override fun next(): VerificationCode = VerificationCode.fromNumber(random.nextInt(UPPER_BOUND))

    private companion object {
        const val UPPER_BOUND = 1_000_000
    }
}
