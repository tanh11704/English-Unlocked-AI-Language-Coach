package com.englishunlocked.aigateway.infrastructure

import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.application.ModelRoute
import com.englishunlocked.aigateway.application.ModelRouter
import tools.jackson.databind.json.JsonMapper
import java.math.RoundingMode
import kotlin.time.TimeSource

internal class RecordedProvider(
    private val adapter: OpenAiAdapter,
    private val recorder: UsageRecorder,
    private val router: ModelRouter = ModelRouter { null },
) {
    private val json = JsonMapper.builder().build()
    private val registry = PromptRegistry()
    private val renderer = PromptRenderer()

    fun execute(
        route: ModelRoute,
        request: AiRequest,
    ): String {
        val version = registry.resolve(request.promptRef)
        val prompt = renderer.render(version, request)
        val validator = OutputValidator(version.schema)
        val first = attempt(route, request, prompt, validator)
        if (first.valid) return first.content
        check(request.task != AiTask.OUTPUT_REPAIR) { "Invalid AI output" }
        val repairRoute = checkNotNull(router.route(AiTask.OUTPUT_REPAIR)) { "Invalid AI output" }
        val repairRequest = request.copy(task = AiTask.OUTPUT_REPAIR)
        val repairPrompt = renderer.repair(prompt, first.content)
        val repaired = attempt(repairRoute, repairRequest, repairPrompt, validator)
        check(repaired.valid) { "Invalid AI output" }
        return repaired.content
    }

    private class Attempt(
        val content: String,
        val valid: Boolean,
    )

    private fun attempt(
        route: ModelRoute,
        request: AiRequest,
        prompt: RenderedPrompt,
        validator: OutputValidator,
    ): Attempt {
        val params = json.readTree(route.params)
        val inputRate = params.required("input_usd_per_million").asString().toBigDecimal()
        val outputRate = params.required("output_usd_per_million").asString().toBigDecimal()
        require(inputRate.signum() >= 0 && outputRate.signum() >= 0)
        val start = TimeSource.Monotonic.markNow()
        var completion: Completion? = null
        var status = "provider_error"
        // use giữ lỗi xử lý chính và gắn lỗi ghi usage vào suppressed khi cả hai cùng lỗi.
        val recordUsage =
            AutoCloseable {
                val input = completion?.input ?: 0
                val output = completion?.output ?: 0
                val total = inputRate * input.toBigDecimal() + outputRate * output.toBigDecimal()
                val cost = total.movePointLeft(USD_SCALE).setScale(USD_SCALE, RoundingMode.HALF_UP)
                val latency = start.elapsedNow().inWholeMilliseconds.toInt()
                val usage = Usage(request.task, route, input, output, latency, cost, status)
                recorder.record(usage, request.userId, request.promptRef.substringAfter('/'))
            }
        recordUsage.use {
            val result = adapter.generate(route, prompt.system, prompt.user)
            completion = result
            status = "invalid_output"
            val valid = validator.accepts(result.content)
            if (valid) status = "success"
            return Attempt(result.content, valid)
        }
    }

    private companion object {
        const val USD_SCALE = 6
    }
}
