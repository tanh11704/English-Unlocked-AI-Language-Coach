package com.englishunlocked.configuration

import com.englishunlocked.aigateway.api.AiGateway
import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.auth.AuthTestConfig
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles

@SpringBootTest
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class AiGatewayIT(
    @Autowired private val gateway: AiGateway,
) {
    @Test
    fun unconfiguredTaskNeedsNoProviderCredentials() {
        gateway.execute(AiRequest(AiTask.GRAMMAR_CORRECT, "fixture/v1")) shouldBe null
    }
}
