package com.englishunlocked.aigateway.infrastructure

import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.domain.BudgetGuard
import com.englishunlocked.aigateway.infrastructure.jooq.tables.AiUsageLog.AI_USAGE_LOG
import com.englishunlocked.aigateway.infrastructure.jooq.tables.Budget.BUDGET
import com.englishunlocked.aigateway.infrastructure.jooq.tables.BudgetAudit.BUDGET_AUDIT
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.slf4j.LoggerFactory
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import java.time.OffsetDateTime
import java.util.UUID

internal class JooqBudgets(
    private val db: DSLContext,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val logger = LoggerFactory.getLogger(JooqBudgets::class.java)

    data class Excess(
        val id: UUID,
        val spent: BigDecimal,
        val limit: BigDecimal,
    )

    fun exceeded(userId: UUID?): Excess? =
        with(BUDGET) {
            val applicable = userId?.let { SCOPE_REF.eq(it.toString()) } ?: DSL.falseCondition()
            val applicableBudgets =
                db
                    .select(BUDGET, DSL.currentOffsetDateTime())
                    .from(this)
                    .where(SCOPE.eq("GLOBAL").or(applicable))
                    .orderBy(SCOPE.desc(), PERIOD.asc())
                    .fetch()
            val now = applicableBudgets.firstOrNull()?.value2() ?: return@with null
            if (logger.isDebugEnabled) {
                val offset = Duration.between(clock.instant(), now.toInstant())
                logger.debug("Database clock offset in ms: {}", offset.toMillis())
            }
            applicableBudgets.firstNotNullOfOrNull { (budget, _) ->
                val start = BudgetGuard.periodStart(now, budget.period)
                val owner = if (budget.scope == "USER") userId else null
                val spent = total(owner, start, now)
                val limit = budget.limitUsd
                if (BudgetGuard.exceeded(spent, limit)) Excess(budget.id, spent, limit) else null
            }
        }

    private fun total(
        owner: UUID?,
        start: OffsetDateTime,
        now: OffsetDateTime,
    ): BigDecimal =
        with(AI_USAGE_LOG) {
            val filter = owner?.let { USER_ID.eq(it) } ?: DSL.noCondition()
            db
                .select(DSL.sum(COST_USD))
                .from(this)
                .where(CREATED_AT.between(start, now).and(filter))
                .fetchOne()
                ?.value1() ?: BigDecimal.ZERO
        }

    fun audit(
        excess: Excess,
        task: AiTask,
        from: String,
        to: String,
    ) {
        with(BUDGET_AUDIT) {
            db
                .insertInto(this)
                .set(BUDGET_ID, excess.id)
                .set(TASK, task.name)
                .set(FROM_MODEL, from)
                .set(TO_MODEL, to)
                .set(REASON, "BUDGET_EXCEEDED")
                .set(SPENT_USD, excess.spent)
                .set(LIMIT_USD, excess.limit)
                .execute()
        }
    }
}
