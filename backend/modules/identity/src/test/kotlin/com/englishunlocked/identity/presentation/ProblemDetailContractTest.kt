package com.englishunlocked.identity.presentation

import com.englishunlocked.contract.model.ProblemDetail
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.EmailAlreadyUsedException
import com.englishunlocked.identity.domain.UserId
import com.englishunlocked.identity.domain.UserNotFoundException
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProblemDetailContractTest {
    @Test
    fun identityCodesAreDeclaredInOpenApi() {
        val codes =
            listOf(
                EmailAlreadyUsedException(Email.of("an@example.com")).errorCode,
                UserNotFoundException(UserId.new()).errorCode,
            )
        val codeType = ProblemDetail::class.java.getDeclaredField("errorCode").type
        val declared = codeType.enumConstants.orEmpty().map { it.toString() }
        assertTrue(declared.containsAll(codes), "Expected OpenAPI to declare $codes, found $declared")
    }
}
