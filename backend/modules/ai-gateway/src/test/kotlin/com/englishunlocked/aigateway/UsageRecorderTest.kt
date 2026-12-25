package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.application.ModelRoute
import com.englishunlocked.aigateway.infrastructure.Usage
import com.englishunlocked.aigateway.infrastructure.UsageRecorder
import io.kotest.matchers.shouldBe
import io.opentelemetry.api.common.AttributeKey
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import org.flywaydb.core.Flyway
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.junit.jupiter.api.Test
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.math.BigDecimal

@Testcontainers
class UsageRecorderTest {
    @Container
    val postgres =
        PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"),
        )

    private fun record(check: (DSLContext, InMemorySpanExporter) -> Unit) {
        Flyway
            .configure()
            .dataSource(postgres.jdbcUrl, postgres.username, postgres.password)
            .locations(System.getProperty("ai.flyway.locations"))
            .load()
            .migrate()
        val exporter = InMemorySpanExporter.create()
        SdkTracerProvider.builder().addSpanProcessor(SimpleSpanProcessor.create(exporter)).build().use { sdk ->
            postgres.createConnection("").use { connection ->
                val db = DSL.using(connection)
                val usage =
                    Usage(
                        AiTask.GRAMMAR_CORRECT,
                        ModelRoute("openai", "fixture-model"),
                        inputTokens = 8,
                        outputTokens = 3,
                        latencyMs = 125,
                        costUsd = BigDecimal("0.000042"),
                        status = "success",
                    )
                UsageRecorder(db, sdk.get("test")).record(usage)
                check(db, exporter)
            }
        }
    }

    @Test
    fun persistsUsage() {
        record { db, exporter ->
            val rows = db.fetch("select * from ai.ai_usage_log")
            rows.size shouldBe 1
            val row = rows.single()
            row["task"] shouldBe "GRAMMAR_CORRECT"
            row["provider"] shouldBe "openai"
            row["model"] shouldBe "fixture-model"
            row["input_tokens"] shouldBe 8
            row["output_tokens"] shouldBe 3
            row["latency_ms"] shouldBe 125
            row["cost_usd"] shouldBe BigDecimal("0.000042")
            row["status"] shouldBe "success"
            row["trace_id"] shouldBe exporter.finishedSpanItems.single().traceId
        }
    }

    @Test
    fun exportsUsageSpan() {
        record { _, exporter ->
            exporter.finishedSpanItems.size shouldBe 1
            val attrs = exporter.finishedSpanItems.single().attributes
            attrs.get(AttributeKey.longKey("gen_ai.usage.input_tokens")) shouldBe 8L
            attrs.get(AttributeKey.longKey("gen_ai.usage.output_tokens")) shouldBe 3L
            attrs.get(AttributeKey.longKey("ai.latency_ms")) shouldBe 125L
            attrs.get(AttributeKey.doubleKey("ai.cost_usd")) shouldBe 0.000042
        }
    }
}
