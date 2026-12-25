package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.application.ModelRoute
import com.englishunlocked.aigateway.infrastructure.JooqModelRouter
import io.kotest.matchers.shouldBe
import org.flywaydb.core.Flyway
import org.jooq.impl.DSL
import org.junit.jupiter.api.Test
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.util.UUID

@Testcontainers
class ModelRouterTest {
    @Container
    val postgres =
        PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"),
        )

    @Test
    fun routesOnlyEnabledTasks() {
        Flyway
            .configure()
            .dataSource(postgres.jdbcUrl, postgres.username, postgres.password)
            .locations(System.getProperty("ai.flyway.locations"))
            .load()
            .migrate()

        postgres.createConnection("").use { connection ->
            val db = DSL.using(connection)
            val router = JooqModelRouter(db)
            val model = UUID.randomUUID().toString()
            db.execute(
                """
                insert into ai.ai_model_config(task, provider, model, params, enabled)
                values ('GRAMMAR_CORRECT', 'openai', ?, '{}', true),
                       ('CHAT_FAST', 'openai', 'disabled', '{}', false)
                """.trimIndent(),
                model,
            )

            router.route(AiTask.CHAT_FAST) shouldBe null
            router.route(AiTask.TUTOR_EXPLAIN) shouldBe null
            router.route(AiTask.GRAMMAR_CORRECT) shouldBe ModelRoute("openai", model)
        }
    }
}
