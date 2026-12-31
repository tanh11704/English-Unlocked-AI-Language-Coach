package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.application.ModelRoute
import com.englishunlocked.aigateway.infrastructure.Completion
import com.englishunlocked.aigateway.infrastructure.GatewayConfiguration
import com.englishunlocked.aigateway.infrastructure.JooqBudgets
import com.englishunlocked.aigateway.infrastructure.JooqModelRouter
import com.englishunlocked.aigateway.infrastructure.OpenAiAdapter
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.opentelemetry.api.OpenTelemetry
import org.flywaydb.core.Flyway
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Testcontainers
class BudgetGuardIntegrationTest {
    companion object {
        @Container
        @JvmStatic
        val postgres =
            PostgreSQLContainer(
                DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"),
            )

        @BeforeAll
        @JvmStatic
        fun migrate() {
            Flyway
                .configure()
                .dataSource(postgres.jdbcUrl, postgres.username, postgres.password)
                .locations(System.getProperty("ai.flyway.locations"))
                .load()
                .migrate()
        }
    }

    private val user = UUID.randomUUID()
    private val request = AiRequest(AiTask.GRAMMAR_CORRECT, "fixture/v1", user, mapOf("x" to "private-example"))
    private val models = mutableListOf<String>()
    private var output = "{}"

    @Test
    fun migratesBudgetAndAudit() {
        postgres.createConnection("").use {
            DSL
                .using(it)
                .fetch(
                    """
                    select table_name from information_schema.tables
                    where table_schema='ai' and table_name in ('budget','budget_audit')
                    order by table_name
                    """.trimIndent(),
                ).map { row -> row["table_name"] } shouldBe listOf("budget", "budget_audit")
        }
    }

    @Test
    fun switchesOnlyAfterCrossingGlobalMonthlyLimit() {
        scenario {
            spend(UUID.randomUUID(), "0.999997")
            call()
            call()
            call()
            models shouldBe listOf("primary", "primary", "cheap")
        }
    }

    @Test
    fun isolatesDailySpendByUser() {
        scenario(user) {
            spend(UUID.randomUUID(), "2")
            call()
            spend(user, "1")
            call()
            models shouldBe listOf("primary", "cheap")
        }
    }

    @Test
    fun restoresPrimaryAfterDailyReset() {
        scenario(user) { verifyReset("1 day") }
    }

    @Test
    fun restoresPrimaryAfterMonthlyReset() {
        scenario { verifyReset("1 month") }
    }

    private fun DSLContext.verifyReset(age: String) {
        spend(user, "2")
        call()
        execute("update ai.ai_usage_log set created_at = created_at - cast(? as interval)", age)
        call()
        models shouldBe listOf("cheap", "primary")
    }

    @Test
    fun stopsWhenTargetIsMissing() {
        scenario {
            execute("delete from ai.ai_model_config where task='CHAT_FAST'")
            verifyStopped()
        }
    }

    @Test
    fun stopsWhenTargetIsDisabled() {
        scenario {
            execute("update ai.ai_model_config set enabled=false where task='CHAT_FAST'")
            verifyStopped()
        }
    }

    private fun DSLContext.verifyStopped() {
        spend(user, "2")
        val result = call()
        models shouldBe emptyList<String>()
        result shouldBe null
    }

    @Test
    fun auditsOnlyDegradedCallsWithoutLearnerContent() {
        scenario {
            call()
            spend(user, "2")
            call()
            val rows = fetch("select *, row_to_json(a)::text as payload from ai.budget_audit a")
            rows.size shouldBe 1
            val row = rows.single()
            row["from_model"] shouldBe "primary"
            row["to_model"] shouldBe "cheap"
            row["reason"] shouldBe "BUDGET_EXCEEDED"
            row["payload"].toString().contains("private-example") shouldBe false
        }
    }

    @Test
    fun rejectsInvalidDegradedOutput() {
        scenario {
            spend(user, "2")
            output = "[]"
            assertThrows<IllegalStateException> { call() }
            fetch("select model, status from ai.ai_usage_log where status='invalid_output'")
                .map { it["model"] } shouldBe listOf("cheap")
        }
    }

    @Test
    fun stopsEvaluationBeforeComparingDifferentModels() {
        scenario {
            val adapter = mockk<OpenAiAdapter>()
            every { adapter.generate(any(), any(), any()) } answers {
                models.add(firstArg<ModelRoute>().model)
                if (models.size == 1) spend(user, "2")
                Completion("""{"answer":"ok"}""", 1, 1)
            }
            val job =
                JsonMapper.builder().build().readTree(
                    """
                    {"task":"GRAMMAR_CORRECT","cases":[
                      {"ref":"fixture/v1","input":"a","expected":["ok"]},
                      {"ref":"fixture/v1","input":"b","expected":["ok"]}
                    ]}
                    """.trimIndent(),
                )
            val runner = EvaluationRunner(JooqModelRouter(this), adapter)
            val failure = runCatching { runner.run(job) }.exceptionOrNull()
            models shouldBe listOf("primary")
            (failure is IllegalStateException) shouldBe true
            fetchCount(DSL.table("ai.budget_audit")) shouldBe 0
        }
    }

    @Test
    fun includesRecordedSpendWhenJvmClockLagsDatabase() {
        scenario {
            spend(user, "2")
            val dbTime = fetchSingle("select now()").get(0, OffsetDateTime::class.java)
            val laggingClock = Clock.fixed(dbTime.toInstant().minusSeconds(2), ZoneOffset.UTC)
            JooqBudgets(this, laggingClock).exceeded(user)?.spent shouldBe "2.000000".toBigDecimal()
        }
    }

    @Test
    fun rejectsSameModelWithDifferentProviderCasing() {
        scenario {
            execute("update ai.ai_model_config set provider='OpenAI', model='primary' where task='CHAT_FAST'")
            verifyStopped()
            fetchCount(DSL.table("ai.budget_audit")) shouldBe 0
        }
    }

    @Test
    fun rejectsMoreExpensiveTarget() {
        verifyRejectedRates(4, 7)
    }

    @Test
    fun rejectsEqualRates() {
        verifyRejectedRates(3, 6)
    }

    @Test
    fun rejectsLowerInputButHigherOutputRate() {
        verifyRejectedRates(1, 7)
    }

    @Test
    fun rejectsHigherInputButLowerOutputRate() {
        verifyRejectedRates(4, 1)
    }

    private fun verifyRejectedRates(
        input: Int,
        outputRate: Int,
    ) {
        scenario {
            execute(
                """
                update ai.ai_model_config
                set params=jsonb_build_object('input_usd_per_million', ?::int, 'output_usd_per_million', ?::int)
                where task='CHAT_FAST'
                """.trimIndent(),
                input,
                outputRate,
            )
            verifyStopped()
            fetchCount(DSL.table("ai.budget_audit")) shouldBe 0
        }
    }

    @Test
    fun degradesRepairWhenFirstAttemptCrossesUserLimit() {
        scenario(user) {
            execute(
                """
                insert into ai.ai_model_config(task,provider,model,params,degrade_to)
                select 'OUTPUT_REPAIR',provider,'repair',params,'CHAT_FAST'
                from ai.ai_model_config where task='GRAMMAR_CORRECT'
                """.trimIndent(),
            )
            spend(user, "1")
            val adapter = mockk<OpenAiAdapter>()
            every { adapter.generate(any(), any(), any()) } answers {
                models.add(firstArg<ModelRoute>().model)
                Completion(if (models.size == 1) "[]" else "{}", 1, 0)
            }
            GatewayConfiguration().aiGateway(this, OpenTelemetry.noop(), adapter).execute(request) shouldBe "{}"
            models shouldBe listOf("primary", "cheap")
            val audit = fetch("select task,from_model,to_model from ai.budget_audit").single()
            audit["task"] shouldBe "OUTPUT_REPAIR"
            audit["from_model"] shouldBe "repair"
            audit["to_model"] shouldBe "cheap"
            val usage = fetch("select user_id,model,status from ai.ai_usage_log where task='OUTPUT_REPAIR'").single()
            usage["user_id"] shouldBe user
            usage["model"] shouldBe "cheap"
            usage["status"] shouldBe "success"
        }
    }

    private fun DSLContext.call(): String? {
        val adapter = mockk<OpenAiAdapter>()
        every { adapter.generate(any(), any(), any()) } answers {
            models.add(firstArg<ModelRoute>().model)
            Completion(output, 1, 0)
        }
        return GatewayConfiguration().aiGateway(this, OpenTelemetry.noop(), adapter).execute(request)
    }

    private fun DSLContext.spend(
        owner: UUID,
        amount: String,
    ) {
        execute(
            """
            insert into ai.ai_usage_log(id,user_id,task,provider,model,cost_usd,latency_ms,status)
            values (gen_random_uuid(),?,'GRAMMAR_CORRECT','openai','primary',?,1,'success')
            """.trimIndent(),
            owner,
            amount.toBigDecimal(),
        )
    }

    private fun scenario(
        owner: UUID? = null,
        check: DSLContext.() -> Unit,
    ) {
        postgres.createConnection("").use { connection ->
            connection.autoCommit = false
            try {
                val db = DSL.using(connection)
                db.execute(
                    "insert into ai.budget(id,scope,scope_ref,period,limit_usd) values(gen_random_uuid(),?,?,?,1)",
                    if (owner == null) "GLOBAL" else "USER",
                    owner?.toString(),
                    if (owner == null) "MONTHLY" else "DAILY",
                )
                db.execute(
                    """
                    insert into ai.ai_model_config(task,provider,model,params,degrade_to) values
                    ('GRAMMAR_CORRECT','openai','primary','{"input_usd_per_million":3,"output_usd_per_million":6}','CHAT_FAST'),
                    ('CHAT_FAST','openai','cheap','{"input_usd_per_million":1,"output_usd_per_million":2}',null)
                    """.trimIndent(),
                )
                db.check()
            } finally {
                connection.rollback()
            }
        }
    }
}
