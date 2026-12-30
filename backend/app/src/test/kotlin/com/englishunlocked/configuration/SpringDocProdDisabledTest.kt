package com.englishunlocked.configuration

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer
import org.springframework.context.support.GenericApplicationContext

class SpringDocProdDisabledTest {
    private fun loadEnv(vararg profiles: String) =
        GenericApplicationContext().use { context ->
            if (profiles.isNotEmpty()) {
                context.environment.setActiveProfiles(*profiles)
            }
            ConfigDataApplicationContextInitializer().initialize(context)
            mapOf(
                "apiDocs" to context.environment.getProperty("springdoc.api-docs.enabled"),
                "swaggerUi" to context.environment.getProperty("springdoc.swagger-ui.enabled"),
                "version" to context.environment.getProperty("springdoc.api-docs.version"),
            )
        }

    @Test
    fun `should disable springdoc api-docs and swagger-ui by default`() {
        val props = loadEnv()
        assertEquals("false", props["apiDocs"])
        assertEquals("false", props["swaggerUi"])
    }

    @Test
    fun `should disable springdoc api-docs and swagger-ui in prod profile`() {
        val props = loadEnv("prod")
        assertEquals("false", props["apiDocs"])
        assertEquals("false", props["swaggerUi"])
    }

    @ParameterizedTest
    @ValueSource(strings = ["local", "dev"])
    fun `should enable springdoc OpenAPI 3_0 and swagger-ui in local and dev profiles`(profile: String) {
        val props = loadEnv(profile)
        assertEquals("true", props["apiDocs"])
        assertEquals("true", props["swaggerUi"])
        assertEquals("OPENAPI_3_0", props["version"])
    }
}
