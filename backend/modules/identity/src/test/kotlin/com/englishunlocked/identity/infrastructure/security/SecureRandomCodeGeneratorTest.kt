package com.englishunlocked.identity.infrastructure.security

import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.string.shouldMatch
import org.junit.jupiter.api.Test

class SecureRandomCodeGeneratorTest {
    @Test
    fun `should produce six digit codes with variety`() {
        val generator = SecureRandomCodeGenerator()
        val codes = (1..200).map { generator.next().value }

        codes.forEach { it shouldMatch Regex("^[0-9]{6}$") }
        codes.toSet().size shouldBeGreaterThan 190
    }
}
