package com.englishunlocked.aigateway.infrastructure

import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.application.ModelRoute
import com.englishunlocked.aigateway.application.ModelRouter
import com.englishunlocked.aigateway.infrastructure.jooq.tables.AiModelConfig.AI_MODEL_CONFIG
import org.jooq.DSLContext

class JooqModelRouter(
    private val db: DSLContext,
) : ModelRouter {
    override fun route(task: AiTask): ModelRoute? =
        with(AI_MODEL_CONFIG) {
            db
                .select(PROVIDER, MODEL, PARAMS)
                .from(this)
                .where(TASK.eq(task.name).and(ENABLED.isTrue))
                .fetchOne { ModelRoute(it.value1(), it.value2(), it.value3().data()) }
        }
}
