package com.englishunlocked.aigateway.infrastructure

import java.util.Properties

internal data class PromptVersion(
    val template: String,
    val schema: String,
    val legacy: Boolean = false,
)

internal class PromptRegistry {
    private enum class Status { DRAFT, CANARY, ACTIVE, RETIRED }

    private val reference = Regex("[a-zA-Z0-9_-]+/[a-zA-Z0-9_-][a-zA-Z0-9._-]*")

    fun resolve(ref: String): PromptVersion {
        require(reference.matches(ref))
        val agent = ref.substringBefore('/')
        val version = ref.substringAfter('/')
        val registry = Properties()
        resource("$agent/registry.properties").use { registry.load(it) }
        val status = Status.entries.find { it.name == registry.getProperty(version) }
        check(status == Status.ACTIVE || status == Status.CANARY) { "Prompt version unavailable" }
        return PromptVersion(
            readText("$ref/prompt.md"),
            readText("$ref/schema.json"),
            registry.getProperty("legacy/$version") == "true",
        )
    }

    private fun readText(path: String) = resource(path).use { it.readText() }

    private fun resource(path: String) =
        checkNotNull(javaClass.getResourceAsStream("/$path")) { "Missing prompt resource" }.bufferedReader()
}
