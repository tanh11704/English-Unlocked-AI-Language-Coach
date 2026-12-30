package com.englishunlocked.openapi

import io.swagger.v3.core.converter.AnnotatedType
import io.swagger.v3.core.converter.ModelConverter
import io.swagger.v3.core.converter.ModelConverterContext
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.Paths
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.media.Schema
import io.swagger.v3.oas.models.security.SecurityScheme
import io.swagger.v3.oas.models.servers.Server
import org.springdoc.core.customizers.OpenApiCustomizer
import org.springdoc.core.utils.SpringDocUtils
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tools.jackson.databind.JavaType
import java.util.TreeMap
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor

@Configuration(proxyBeanMethods = false)
class OpenApiConfig {
    init {
        SpringDocUtils.getConfig().addResponseTypeToIgnore(Unit::class.java)
    }

    @Bean
    fun openApi(): OpenAPI =
        OpenAPI()
            .info(
                Info()
                    .title("English Unlocked API")
                    .version("0.1.0"),
            ).servers(listOf(Server().url("/")))
            .components(
                Components()
                    .addSecuritySchemes(
                        BEARER_AUTH,
                        SecurityScheme()
                            .type(SecurityScheme.Type.HTTP)
                            .scheme("bearer")
                            .bearerFormat("JWT"),
                    ),
            )

    @Bean
    fun kotlinNullabilityModelConverter(): ModelConverter =
        ModelConverter { type: AnnotatedType, context: ModelConverterContext, chain: Iterator<ModelConverter> ->
            val schema = if (chain.hasNext()) chain.next().resolve(type, context, chain) else null
            if (schema == null) return@ModelConverter null
            val rawClass = (type.type as? JavaType)?.rawClass ?: (type.type as? Class<*>)
            val refName = schema.`$ref`?.substringAfterLast("/")
            val target = refName?.let { context.definedModels[it] } ?: schema
            val properties = target.properties
            if (rawClass != null && isProjectKotlinDto(rawClass) && !properties.isNullOrEmpty()) {
                val kClass = rawClass.kotlin
                val nonNullNames =
                    kClass.memberProperties
                        .filter { !it.returnType.isMarkedNullable }
                        .map { it.name }
                        .filter { it in properties }
                val merged = (target.required.orEmpty() + nonNullNames).distinct().sorted()
                target.required = merged.ifEmpty { null }
                // Preserve Kotlin constructor order so swift-openapi-generator init(...) signatures stay intact.
                val constructorOrder =
                    kClass.primaryConstructor
                        ?.parameters
                        ?.mapNotNull { it.name }
                        .orEmpty()
                if (constructorOrder.isNotEmpty()) {
                    val ordered = LinkedHashMap<String, Schema<*>>()
                    constructorOrder.forEach { name ->
                        properties[name]?.let { ordered[name] = it }
                    }
                    properties.forEach { (name, propSchema) ->
                        if (name !in ordered) ordered[name] = propSchema
                    }
                    @Suppress("UNCHECKED_CAST")
                    target.properties = ordered as Map<String, Schema<Any?>>
                }
            }
            schema
        }

    @Bean
    fun deterministicOpenApiCustomizer(): OpenApiCustomizer =
        OpenApiCustomizer { openApi ->
            openApi.paths?.let { existing ->
                val sorted = Paths()
                TreeMap(existing).forEach { (path, item) ->
                    item.readOperations().forEach { op ->
                        op.parameters?.forEach { param -> param.schema?.let(::normalizeSchema) }
                        op.requestBody
                            ?.content
                            ?.values
                            ?.forEach { media -> media.schema?.let(::normalizeSchema) }
                        op.responses?.values?.forEach { resp ->
                            resp.content?.values?.forEach { media -> media.schema?.let(::normalizeSchema) }
                            resp.headers?.values?.forEach { header -> header.schema?.let(::normalizeSchema) }
                        }
                    }
                    sorted.addPathItem(path, item)
                }
                openApi.paths = sorted
            }
            openApi.tags = openApi.tags?.sortedBy { it.name }
            openApi.components?.let { components ->
                components.schemas =
                    components.schemas?.let { schemas ->
                        TreeMap(schemas).onEach { (_, schema) -> normalizeSchema(schema) }
                    }
                components.responses = components.responses?.let { TreeMap(it) }
                components.parameters = components.parameters?.let { TreeMap(it) }
                components.securitySchemes = components.securitySchemes?.let { TreeMap(it) }
            }
        }

    private fun isProjectKotlinDto(rawClass: Class<*>): Boolean =
        rawClass.name.startsWith("com.englishunlocked.") &&
            rawClass.isAnnotationPresent(Metadata::class.java) &&
            !rawClass.isEnum

    @Suppress("UNCHECKED_CAST")
    private fun normalizeSchema(schema: Schema<*>) {
        // Strip null literals appended by Swagger Core 3.0.0 on nullable enums.
        val mutableSchema = schema as Schema<Any?>
        mutableSchema.enum?.let { values ->
            val filtered = values.filterNotNull()
            mutableSchema.enum = filtered.ifEmpty { null }
        }
        // Optionality omits properties from `required`, matching origin/main and avoiding oasdiff nullable drift.
        mutableSchema.nullable = null
        // origin/main omits `format: int32` so swift-openapi-generator maps integers to Swift `Int`.
        if (mutableSchema.type == "integer" && mutableSchema.format == "int32") mutableSchema.format = null
        if (mutableSchema.maxLength == Int.MAX_VALUE) mutableSchema.maxLength = null
        if (mutableSchema.maxItems == Int.MAX_VALUE) mutableSchema.maxItems = null
        mutableSchema.required =
            mutableSchema.required
                ?.distinct()
                ?.sorted()
                ?.ifEmpty { null }
        mutableSchema.properties?.values?.forEach(::normalizeSchema)
        mutableSchema.items?.let(::normalizeSchema)
        (mutableSchema.additionalProperties as? Schema<*>)?.let(::normalizeSchema)
        mutableSchema.allOf?.forEach(::normalizeSchema)
        mutableSchema.oneOf?.forEach(::normalizeSchema)
        mutableSchema.anyOf?.forEach(::normalizeSchema)
    }

    companion object {
        const val BEARER_AUTH = "bearerAuth"
    }
}
