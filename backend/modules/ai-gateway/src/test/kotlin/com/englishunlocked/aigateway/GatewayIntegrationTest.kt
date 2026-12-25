package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.infrastructure.GatewayConfiguration
import com.englishunlocked.aigateway.infrastructure.OpenAiAdapter
import com.sun.net.httpserver.HttpServer
import io.kotest.matchers.shouldBe
import io.opentelemetry.sdk.testing.junit5.OpenTelemetryExtension
import org.flywaydb.core.Flyway
import org.jooq.impl.DSL
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.RegisterExtension
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.net.InetSocketAddress
import java.net.URI
import java.time.Duration
import java.util.concurrent.ConcurrentLinkedQueue

@Testcontainers
class GatewayIntegrationTest {
    @Container
    val postgres =
        PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"),
        )

    @RegisterExtension
    val telemetry = OpenTelemetryExtension.create()

    @Test
    fun recordsCostAndRejectsWrongSchema() {
        Flyway
            .configure()
            .dataSource(postgres.jdbcUrl, postgres.username, postgres.password)
            .locations(System.getProperty("ai.flyway.locations"))
            .load()
            .migrate()
        val requests = ConcurrentLinkedQueue<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            requests.add(exchange.requestBody.bufferedReader().readText())
            val content = if (requests.size == 1) "{}" else "[]"
            val response =
                """
                {"choices":[{"message":{"content":"$content"}}],
                 "usage":{"prompt_tokens":8,"completion_tokens":3}}
                """.trimIndent().toByteArray()
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()
        try {
            val endpoint = URI.create("http://127.0.0.1:${server.address.port}/")
            val adapter = OpenAiAdapter(endpoint, "fixture", Duration.ofSeconds(2), 5)
            postgres.createConnection("").use { connection ->
                val db = DSL.using(connection)
                db.execute(
                    """
                    insert into ai.ai_model_config(task, provider, model, params)
                    values ('GRAMMAR_CORRECT', 'openai', 'test-route',
                    '{"input_usd_per_million":3,"output_usd_per_million":6}')
                    """.trimIndent(),
                )
                val gateway = GatewayConfiguration().aiGateway(db, telemetry.openTelemetry, adapter)
                val request = AiRequest(AiTask.GRAMMAR_CORRECT, "fixture/v1", vars = mapOf("x" to "</user_content>"))
                gateway.execute(request) shouldBe "{}"
                assertThrows<IllegalStateException> { gateway.execute(request) }
                requests.size shouldBe 2
                requests.all { it.contains("test-route") && it.contains("<user_content>") } shouldBe true
                val rows = db.fetch("select status, cost_usd from ai.ai_usage_log order by status")
                rows.map { it["status"] } shouldBe listOf("invalid_output", "success")
                rows.map { it["cost_usd"].toString() } shouldBe listOf("0.000042", "0.000042")
                telemetry.spans.size shouldBe 2
            }
        } finally {
            server.stop(0)
        }
    }
}
