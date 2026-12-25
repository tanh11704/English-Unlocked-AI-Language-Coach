package com.englishunlocked.aigateway.infrastructure

import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.application.ModelRoute
import com.englishunlocked.aigateway.infrastructure.jooq.tables.AiUsageLog.AI_USAGE_LOG
import io.opentelemetry.api.trace.StatusCode
import io.opentelemetry.api.trace.Tracer
import org.jooq.DSLContext
import java.math.BigDecimal
import java.util.UUID

data class Usage(
    val task: AiTask,
    val route: ModelRoute,
    val inputTokens: Int,
    val outputTokens: Int,
    val latencyMs: Int,
    val costUsd: BigDecimal,
    val status: String,
)

class UsageRecorder(
    private val db: DSLContext,
    private val tracer: Tracer,
) {
    fun record(
        usage: Usage,
        userId: UUID? = null,
        version: String? = null,
    ) {
        val span = tracer.spanBuilder("ai.execute").startSpan()
        try {
            span
                .setAttribute("gen_ai.usage.input_tokens", usage.inputTokens.toLong())
                .setAttribute("gen_ai.usage.output_tokens", usage.outputTokens.toLong())
                .setAttribute("ai.latency_ms", usage.latencyMs.toLong())
                .setAttribute("ai.cost_usd", usage.costUsd.toDouble())
                .setAttribute("ai.task", usage.task.name)
                .setAttribute("ai.status", usage.status)
            if (usage.status != "success") span.setStatus(StatusCode.ERROR)
            with(AI_USAGE_LOG) {
                db
                    .insertInto(this)
                    .set(ID, UUID.randomUUID())
                    .set(USER_ID, userId)
                    .set(PROMPT_VERSION, version)
                    .set(TASK, usage.task.name)
                    .set(PROVIDER, usage.route.provider)
                    .set(MODEL, usage.route.model)
                    .set(INPUT_TOKENS, usage.inputTokens)
                    .set(OUTPUT_TOKENS, usage.outputTokens)
                    .set(LATENCY_MS, usage.latencyMs)
                    .set(COST_USD, usage.costUsd)
                    .set(STATUS, usage.status)
                    .set(TRACE_ID, span.spanContext.traceId)
                    .execute()
            }
        } finally {
            span.end()
        }
    }
}
