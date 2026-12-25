package com.englishunlocked.aigateway.infrastructure

import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import tools.jackson.databind.json.JsonMapper

internal class RenderedPrompt(
    val system: String,
    val user: String,
    val schema: String,
)

internal class PromptRenderer {
    private val json = JsonMapper.builder().build()
    private val emptySize = wrap(mapOf("" to "")).toByteArray().size
    private val variable = Regex("""\{\{\s*([\w.-]+)\s*}}""")

    fun render(
        version: PromptVersion,
        request: AiRequest,
    ): RenderedPrompt {
        val instructions =
            variable.replace(assemble(version)) { match ->
                val key = match.groupValues[1]
                require(key in request.vars) { "Missing required prompt variable" }
                "user_content[\"$key\"]"
            }
        require("{{" !in instructions) { "Malformed prompt variable" }
        val context = if (request.task == AiTask.CHAT_FAST) budget(request.vars) else request.vars
        return RenderedPrompt(instructions + "\n\n" + version.schema, wrap(context), version.schema)
    }

    private fun assemble(version: PromptVersion): String {
        val template = version.template.trim().replace("\r\n", "\n")
        require(template.isNotBlank()) { "Empty prompt" }
        if (version.legacy) return template
        val blocks = template.lines()
        val sections = if ("---" in blocks) template.split("\n---\n") else blocks
        require(sections.size == Layer.entries.size && sections.none { it.isBlank() }) { "Incomplete prompt layers" }
        return sections.joinToString("\n\n")
    }

    private enum class Layer { BASE, METHOD, PERSONALITY, PROFILE, MEMORY, TOPIC, CORRECTION }

    fun repair(
        prompt: RenderedPrompt,
        invalidOutput: String,
    ): RenderedPrompt {
        val contract =
            mapOf(
                "task" to AiTask.OUTPUT_REPAIR.name,
                "error" to "SCHEMA_MISMATCH",
                "output_schema" to json.readTree(prompt.schema),
            )
        return RenderedPrompt(
            system = json.writeValueAsString(contract),
            user = wrap(mapOf("invalid_output" to invalidOutput)),
            schema = prompt.schema,
        )
    }

    private fun wrap(values: Map<String, String>): String {
        val data = json.writeValueAsString(values).replace("<", "\\u003c").replace(">", "\\u003e")
        return "<user_content>$data</user_content>"
    }

    // UTF-8 bytes upper-bound byte-level BPE token counts, including JSON escaping.
    private fun budget(values: Map<String, String>): Map<String, String> {
        val result = values.toMutableMap()
        val priority = listOf("profile", "topic", "memory")
        priority.filter { it in values }.forEach { result[it] = "" }
        require(wrap(result).toByteArray().size <= CONTEXT_LIMIT) { "Non-context input exceeds budget" }
        for (key in priority) {
            val value = values[key] ?: continue
            val limit = if (key == "profile") PROFILE_LIMIT else CONTEXT_LIMIT
            val available = minOf(limit, CONTEXT_LIMIT - wrap(result).toByteArray().size)
            result[key] = prefix(value, available)
        }
        return result
    }

    private fun prefix(
        value: String,
        available: Int,
    ): String {
        var low = 0
        var high = value.codePointCount(0, minOf(value.length, available))
        while (low < high) {
            val mid = (low + high + 1) / 2
            val part = value.substring(0, value.offsetByCodePoints(0, mid))
            val size = wrap(mapOf("" to part)).toByteArray().size - emptySize
            if (size <= available) low = mid else high = mid - 1
        }
        return value.substring(0, value.offsetByCodePoints(0, low))
    }

    private companion object {
        const val PROFILE_LIMIT = 200
        const val CONTEXT_LIMIT = 3000
    }
}
