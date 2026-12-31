package com.englishunlocked.aigateway.infrastructure

import com.englishunlocked.aigateway.domain.CoachingSafety
import com.networknt.schema.InputFormat
import com.networknt.schema.SchemaRegistry
import com.networknt.schema.SpecificationVersion
import tools.jackson.core.JacksonException
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

internal class OutputValidator(
    schemaText: String,
) {
    private val schema = schemas.getSchema(schemaText, InputFormat.JSON)

    fun accepts(content: String): Boolean =
        try {
            !parser.readTree(content).isMissingNode && schema.validate(content, InputFormat.JSON).isEmpty()
        } catch (_: JacksonException) {
            false
        }

    fun requireSafeFeedback(content: String) {
        check(isSafe(parser.readTree(content))) { "Unsafe coaching feedback" }
    }

    fun isSafe(node: JsonNode): Boolean =
        when {
            node.isString -> CoachingSafety.safeFeedback(node.asString())
            node.isContainer -> node.all(::isSafe)
            else -> true
        }

    private companion object {
        val schemas = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
        val parser = JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build()
    }
}
