package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.api.AiGateway
import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.infrastructure.GatewayConfiguration
import com.englishunlocked.aigateway.infrastructure.OpenAiAdapter
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import org.springframework.boot.convert.ApplicationConversionService
import org.springframework.boot.test.context.runner.ApplicationContextRunner

class GatewayToggleTest {
    private val runner =
        ApplicationContextRunner()
            .withInitializer { it.beanFactory.conversionService = ApplicationConversionService.getSharedInstance() }
            .withUserConfiguration(GatewayConfiguration::class.java)

    @Test
    fun defaultEnablesOpenAiAdapter() {
        runner.run { context ->
            context.getBeansOfType(OpenAiAdapter::class.java).size shouldBe 1
        }
    }

    @Test
    fun toggleOffDisablesOpenAiAdapterAndReturnsNullFromGateway() {
        runner.withPropertyValues("ai.provider.enabled=false").run { context ->
            context.getBeansOfType(OpenAiAdapter::class.java) shouldBe emptyMap()
            val gateway = context.getBean(AiGateway::class.java)
            gateway shouldNotBe null
            gateway.execute(AiRequest(AiTask.GRAMMAR_CORRECT, "fixture/v1")) shouldBe null
        }
    }
}
