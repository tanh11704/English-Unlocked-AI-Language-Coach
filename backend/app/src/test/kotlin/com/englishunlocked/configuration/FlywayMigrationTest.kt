package com.englishunlocked.configuration

import io.kotest.matchers.shouldBe
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.sql.Connection

@Testcontainers
class FlywayMigrationTest {
    @Container
    val postgres =
        PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"),
        )

    private fun flyway() =
        Flyway
            .configure()
            .dataSource(postgres.jdbcUrl, postgres.username, postgres.password)
            .target("1") // chỉ kiểm tra baseline V1; migration sau có test riêng (vd IdentityMigrationIT)
            .load()

    @Test
    fun baselineTables() {
        flyway().migrate()
        postgres.createConnection("").use { db ->
            db.values(
                """
                select table_schema || '.' || table_name from information_schema.tables
                where table_schema in ('identity', 'infra', 'ai')
                """,
            ) shouldBe
                setOf(
                    "identity.app_user",
                    "infra.outbox_event",
                    "infra.processed_event",
                    "infra.feature_flag",
                    "ai.ai_model_config",
                    "ai.ai_usage_log",
                )
            db.values(
                """
                select column_name || ':' || udt_name || ':' || is_nullable
                from information_schema.columns where table_schema = 'infra' and table_name = 'feature_flag'
                """,
            ) shouldBe
                setOf(
                    "key:text:NO",
                    "value:jsonb:NO",
                    "description:text:YES",
                    "created_at:timestamptz:NO",
                    "updated_at:timestamptz:NO",
                )
            db.values(
                "select indexname from pg_indexes where schemaname = 'ai' and indexname = 'idx_usage_user_day'",
            ) shouldBe
                setOf("idx_usage_user_day")
            db.values(
                """
                select pg_get_constraintdef(oid) from pg_constraint
                where conrelid = 'infra.processed_event'::regclass and contype = 'p'
                """,
            ) shouldBe setOf("PRIMARY KEY (event_id, handler)")
            db.values(
                """
                select udt_name from information_schema.columns
                where table_schema = 'identity' and table_name = 'app_user' and column_name = 'email'
                """,
            ) shouldBe setOf("citext")
        }
    }

    @Test
    fun cleanMigration() {
        val runner = flyway()
        runner.migrate().migrations.map { it.version } shouldBe listOf("1")
        runner.validate()
        runner.migrate().migrationsExecuted shouldBe 0
    }

    @Test
    fun utcTimestamps() {
        flyway().migrate()
        postgres.createConnection("").use { db ->
            db.values(
                """
                select table_name || '.' || column_name from information_schema.columns
                where table_schema in ('identity', 'infra', 'ai') and data_type = 'timestamp with time zone'
                """,
            ) shouldBe
                setOf(
                    "app_user.created_at",
                    "app_user.updated_at",
                    "app_user.deleted_at",
                    "outbox_event.occurred_at",
                    "outbox_event.published_at",
                    "processed_event.processed_at",
                    "ai_usage_log.created_at",
                    "feature_flag.created_at",
                    "feature_flag.updated_at",
                )
            db.values(
                """
                select column_name from information_schema.columns
                where table_schema in ('identity', 'infra', 'ai') and data_type = 'timestamp without time zone'
                """,
            ) shouldBe emptySet<String>()
            db.createStatement().use {
                it.execute("set time zone 'Asia/Ho_Chi_Minh'")
                it.execute(
                    """
                    insert into identity.app_user(id, email, created_at)
                    values (gen_random_uuid(), 'test@example.invalid', '2026-01-01 07:00:00')
                    """,
                )
                it.execute("set time zone 'UTC'")
            }
            db.values("select created_at::text from identity.app_user") shouldBe setOf("2026-01-01 00:00:00+00")
        }
    }

    private fun Connection.values(sql: String): Set<String> =
        createStatement().use { statement ->
            statement.executeQuery(sql).use { rows ->
                buildSet { while (rows.next()) add(rows.getString(1)) }
            }
        }
}
