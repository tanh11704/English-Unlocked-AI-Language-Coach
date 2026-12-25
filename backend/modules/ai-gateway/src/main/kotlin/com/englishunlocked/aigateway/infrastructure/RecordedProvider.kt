package com.englishunlocked.aigateway.infrastructure

import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.application.ModelRoute
import com.networknt.schema.InputFormat
import com.networknt.schema.SchemaRegistry
import com.networknt.schema.SpecificationVersion
import tools.jackson.databind.json.JsonMapper
import java.math.RoundingMode
import kotlin.time.TimeSource

internal class RecordedProvider(
    private val adapter: OpenAiAdapter,
    private val recorder: UsageRecorder,
) {
    private val json = JsonMapper.builder().build()
    private val schemas = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
    private val reference = Regex("[a-zA-Z0-9_-]+/[a-zA-Z0-9_-][a-zA-Z0-9._-]*")

    fun execute(
        route: ModelRoute,
        request: AiRequest,
    ): String {
        val ref = request.promptRef
        require(reference.matches(ref))
        val prompt = resource(ref, "prompt.md")
        val schema = schemas.getSchema(resource(ref, "schema.json"), InputFormat.JSON)
        val params = json.readTree(route.params)
        val inputRate = params.required("input_usd_per_million").asString().toBigDecimal()
        val outputRate = params.required("output_usd_per_million").asString().toBigDecimal()
        require(inputRate.signum() >= 0 && outputRate.signum() >= 0)
        val vars = json.writeValueAsString(request.vars).replace("<", "\\u003c").replace(">", "\\u003e")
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
                recorder.record(usage, request.userId, ref.substringAfter('/'))
            }
        recordUsage.use {
            val result = adapter.generate(route, prompt, "<user_content>$vars</user_content>")
            completion = result
            status = "invalid_output"
            check(schema.validate(result.content, InputFormat.JSON).isEmpty()) { "Invalid AI output" }
            status = "success"
            return result.content
        }
    }

    private fun resource(
        ref: String,
        file: String,
    ): String = checkNotNull(javaClass.getResource("/$ref/$file")) { "Missing prompt resource" }.readText()

    private companion object {
        const val USD_SCALE = 6
    }
}
