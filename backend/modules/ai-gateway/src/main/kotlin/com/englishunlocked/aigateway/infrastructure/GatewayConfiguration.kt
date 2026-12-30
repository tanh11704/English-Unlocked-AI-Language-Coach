package com.englishunlocked.aigateway.infrastructure

import com.englishunlocked.aigateway.api.AiGateway
import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.application.DefaultAiGateway
import io.opentelemetry.api.OpenTelemetry
import org.jooq.DSLContext
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Lazy
import java.net.URI
import java.time.Duration

@Configuration(proxyBeanMethods = false)
class GatewayConfiguration {
    @Bean
    @ConditionalOnProperty(name = ["ai.provider.enabled"], havingValue = "true", matchIfMissing = true)
    fun openAiAdapter(
        @Value("\${ai.openai.api-key:}") key: String,
        @Value("\${ai.openai.timeout:10s}") timeout: Duration,
        @Value("\${ai.openai.breaker-threshold:5}") threshold: Int,
    ): OpenAiAdapter = OpenAiAdapter(URI.create("https://api.openai.com/v1/chat/completions"), key, timeout, threshold)

    @Bean
    @Lazy
    @ConditionalOnProperty(name = ["ai.provider.enabled"], havingValue = "true", matchIfMissing = true)
    fun aiGateway(
        db: DSLContext,
        telemetry: OpenTelemetry,
        adapter: OpenAiAdapter,
    ): AiGateway {
        val recorder = UsageRecorder(db, telemetry.getTracer("ai-gateway"))
        val router = JooqModelRouter(db)
        return DefaultAiGateway(router, RecordedProvider(adapter, recorder, router)::execute)
    }

    @Bean
    @ConditionalOnProperty(name = ["ai.provider.enabled"], havingValue = "false")
    fun disabledAiGateway(): AiGateway =
        object : AiGateway {
            override fun execute(request: AiRequest): String? = null
        }
}
