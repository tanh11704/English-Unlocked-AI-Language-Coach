package com.englishunlocked.aigateway.infrastructure

import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.application.ModelRoute
import com.englishunlocked.aigateway.application.ModelRouter
import com.englishunlocked.aigateway.infrastructure.jooq.tables.AiModelConfig.AI_MODEL_CONFIG
import com.englishunlocked.aigateway.infrastructure.jooq.tables.records.AiModelConfigRecord
import org.jooq.DSLContext
import java.util.UUID

class JooqModelRouter(
    private val db: DSLContext,
) : ModelRouter {
    private val budgets = JooqBudgets(db)

    override fun route(task: AiTask): ModelRoute? = route(task, null)

    override fun route(
        task: AiTask,
        userId: UUID?,
    ): ModelRoute? = resolve(task, userId) { excess, from, to -> budgets.audit(excess, task, from, to) }

    override fun preview(task: AiTask): ModelRoute? = resolve(task, null) { _, _, _ -> }

    private fun resolve(
        task: AiTask,
        userId: UUID?,
        onDegrade: (JooqBudgets.Excess, String, String) -> Unit,
    ): ModelRoute? {
        val primary = enabled(task.name) ?: return null
        val excess = budgets.exceeded(userId)
        return if (excess == null) {
            primary.toRoute()
        } else {
            primary.degradeTo
                ?.let(::enabled)
                ?.takeUnless { it.model == primary.model && it.provider.equals(primary.provider, ignoreCase = true) }
                ?.toRoute()
                ?.takeIf { it.tokenRates().cheaperThan(primary.toRoute().tokenRates()) }
                ?.also { onDegrade(excess, primary.model, it.model) }
        }
    }

    private fun enabled(name: String): AiModelConfigRecord? =
        with(AI_MODEL_CONFIG) {
            db.selectFrom(this).where(TASK.eq(name).and(ENABLED.isTrue)).fetchOne()
        }

    private fun AiModelConfigRecord.toRoute() = ModelRoute(provider, model, params.data())
}
