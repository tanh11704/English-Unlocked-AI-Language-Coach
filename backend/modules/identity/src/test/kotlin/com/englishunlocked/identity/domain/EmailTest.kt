package com.englishunlocked.identity.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class EmailTest {
    @Test
    fun `should normalize email when created from raw input`() {
        Email.of(" An@Example.COM ").value shouldBe "an@example.com"
    }

    @Test
    fun `should reject email when format is invalid`() {
        shouldThrow<IllegalArgumentException> {
            Email.of("not-an-email")
        }
    }
}
