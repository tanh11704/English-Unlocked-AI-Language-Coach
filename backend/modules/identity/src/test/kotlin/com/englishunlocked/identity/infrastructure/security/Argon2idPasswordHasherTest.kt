package com.englishunlocked.identity.infrastructure.security

import com.englishunlocked.identity.domain.Password
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.Test

class Argon2idPasswordHasherTest {
    private val hasher = Argon2idPasswordHasher()
    private val password = Password.of("correct horse battery")

    @Test
    fun `should hash with argon2id`() {
        hasher.hash(password).value shouldStartWith "\$argon2id\$"
    }

    @Test
    fun `should match only the original password`() {
        val hash = hasher.hash(password)

        hasher.matches(password, hash) shouldBe true
        hasher.matches(Password.of("wrong horse battery"), hash) shouldBe false
    }

    @Test
    fun `should salt each hash`() {
        hasher.hash(password) shouldNotBe hasher.hash(password)
    }
}
