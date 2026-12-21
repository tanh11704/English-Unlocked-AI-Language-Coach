package com.englishunlocked.platform.privacy

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class PiiMaskerTest {
    @Test
    fun masksMultipleContactsWithoutChangingContext() {
        val input = "email=an+test@example.com, phone=0912 345 678; cc=<other@example.org>"
        val masked = PiiMasker.mask(input)
        masked shouldBe "email=[email], phone=[phone]; cc=<[email]>"
        PiiMasker.mask(masked) shouldBe masked
    }

    @Test
    fun keepsOperationalMetadata() {
        val message = "POST /api/v1/users status=409 elapsed=125ms"
        PiiMasker.mask(message) shouldBe message
    }
}
