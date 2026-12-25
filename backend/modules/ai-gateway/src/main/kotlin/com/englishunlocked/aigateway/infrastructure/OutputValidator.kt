package com.englishunlocked.aigateway.infrastructure

import com.networknt.schema.InputFormat
import com.networknt.schema.SchemaRegistry
import com.networknt.schema.SpecificationVersion
import tools.jackson.core.JacksonException
import tools.jackson.databind.DeserializationFeature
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

    private companion object {
        val schemas = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
        val parser = JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build()
    }
}
