package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.infrastructure.Completion
import com.englishunlocked.aigateway.infrastructure.GatewayConfiguration
import com.englishunlocked.aigateway.infrastructure.OpenAiAdapter
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.opentelemetry.api.OpenTelemetry
import org.flywaydb.core.Flyway
import org.jooq.impl.DSL
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName

@Testcontainers
class OutputValidatorTest {
    @Container
    val postgres =
        PostgreSQLContainer(DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"))

    private val adapter = mockk<OpenAiAdapter>()
    private val request = AiRequest(AiTask.GRAMMAR_CORRECT, "fixture/v1")

    private fun exercise(
        original: String = "[]",
        repaired: String = "{}",
        enabled: Boolean = true,
        check: (Result<String?>, org.jooq.DSLContext) -> Unit,
    ) {
        Flyway
            .configure()
            .dataSource(postgres.jdbcUrl, postgres.username, postgres.password)
            .locations(System.getProperty("ai.flyway.locations"))
            .load()
            .migrate()
        postgres.createConnection("").use { connection ->
            val db = DSL.using(connection)
            db.execute(
                """
                insert into ai.ai_model_config(task, provider, model, params, enabled)
                values ('GRAMMAR_CORRECT','openai','primary-model','{"input_usd_per_million":5,"output_usd_per_million":10}',true),
                       ('OUTPUT_REPAIR','openai','cheap-model','{"input_usd_per_million":1,"output_usd_per_million":2}',?)
                """.trimIndent(),
                enabled,
            )
            every { adapter.generate(match { it.model == "primary-model" }, any(), any()) } returns
                Completion(original, 8, 3)
            every { adapter.generate(match { it.model == "cheap-model" }, any(), any()) } returns
                Completion(repaired, 10, 2)
            val gateway = GatewayConfiguration().aiGateway(db, OpenTelemetry.noop(), adapter)
            check(runCatching { gateway.execute(request) }, db)
        }
    }

    @Test
    fun repairsInvalidOutputExactlyOnce() {
        exercise { result, _ ->
            result.getOrThrow() shouldBe "{}"
            verify(exactly = 1) { adapter.generate(match { it.model == "cheap-model" }, any(), any()) }
            verify(exactly = 2) { adapter.generate(any(), any(), any()) }
        }
    }

    @Test
    fun rejectsInvalidRepairedOutput() {
        exercise(repaired = "[]") { result, _ ->
            assertThrows<IllegalStateException> { result.getOrThrow() }
            verify(exactly = 1) { adapter.generate(match { it.model == "cheap-model" }, any(), any()) }
            verify(exactly = 2) { adapter.generate(any(), any(), any()) }
        }
    }

    @Test
    fun recordsRepairUsage() {
        exercise { _, db ->
            val rows = db.fetch("select * from ai.ai_usage_log order by task")
            rows.map { it["task"] } shouldBe listOf("GRAMMAR_CORRECT", "OUTPUT_REPAIR")
            rows.map { it["status"] } shouldBe listOf("invalid_output", "success")
            rows.last()["cost_usd"].toString() shouldBe "0.000014"
        }
    }

    @Test
    fun skipsRepairForValidOutput() {
        exercise(original = "{}") { result, _ ->
            result.getOrThrow() shouldBe "{}"
            verify(exactly = 1) { adapter.generate(any(), any(), any()) }
        }
    }

    @Test
    fun failsClosedWithoutRepairRoute() {
        exercise(enabled = false) { result, _ ->
            assertThrows<IllegalStateException> { result.getOrThrow() }
            verify(exactly = 1) { adapter.generate(any(), any(), any()) }
        }
    }
}
