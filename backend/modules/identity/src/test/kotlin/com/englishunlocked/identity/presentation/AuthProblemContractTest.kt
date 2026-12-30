package com.englishunlocked.identity.presentation

import com.englishunlocked.identity.domain.InvalidCredentialsException
import com.englishunlocked.identity.domain.PasswordInvalidException
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.RegistrationNotFoundException
import com.englishunlocked.identity.domain.ResendTooSoonException
import com.englishunlocked.identity.domain.VerificationCodeExhaustedException
import com.englishunlocked.identity.domain.VerificationCodeExpiredException
import com.englishunlocked.identity.domain.VerificationCodeInvalidException
import com.englishunlocked.platform.web.ApiProblemDetail
import io.kotest.matchers.collections.shouldContainAll
import org.junit.jupiter.api.Test
import java.time.Duration

/** Hợp đồng: mọi errorCode của AC1 có trong OpenAPI (spec-first, xanh ngay là đúng kỳ vọng). */
class AuthProblemContractTest {
    @Test
    fun `should declare every AC1 error code in OpenAPI`() {
        val id = RegistrationId.new()
        val codes =
            listOf(
                RegistrationNotFoundException(id),
                VerificationCodeInvalidException(4),
                VerificationCodeExhaustedException(),
                VerificationCodeExpiredException(),
                ResendTooSoonException(Duration.ofSeconds(1)),
                InvalidCredentialsException(),
                PasswordInvalidException(),
            ).map { it.errorCode } + "UNAUTHENTICATED"
        val declared =
            ApiProblemDetail::class.java
                .getDeclaredField("errorCode")
                .type.enumConstants
                .orEmpty()
                .map { it.toString() }

        declared shouldContainAll codes
    }
}
