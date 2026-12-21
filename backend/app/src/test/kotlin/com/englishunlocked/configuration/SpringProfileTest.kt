package com.englishunlocked.configuration

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer
import org.springframework.context.support.GenericApplicationContext
import org.springframework.core.env.MapPropertySource
import java.util.UUID

class SpringProfileTest {
    @ParameterizedTest
    @ValueSource(strings = ["local", "dev", "prod"])
    fun `should load service settings and externally supplied credentials for each profile`(profile: String) {
        val dbCredential = UUID.randomUUID().toString()
        val redisCredential = UUID.randomUUID().toString()
        val storageCredential = UUID.randomUUID().toString()
        GenericApplicationContext().use { context ->
            val env = context.environment
            env.setActiveProfiles(profile)
            val inputs =
                mapOf(
                    "POSTGRES_PASSWORD" to dbCredential,
                    "REDIS_PASSWORD" to redisCredential,
                    "MINIO_ROOT_USER" to "test-user",
                    "MINIO_ROOT_PASSWORD" to storageCredential,
                    "POSTGRES_HOST" to "db.example",
                    "POSTGRES_PORT" to "5432",
                    "POSTGRES_DB" to "english",
                    "REDIS_HOST" to "redis.example",
                    "MINIO_ENDPOINT" to "https://storage.example",
                )
            env.propertySources.addFirst(MapPropertySource("inputs", inputs))
            ConfigDataApplicationContextInitializer().initialize(context)
            assertEquals(profile, env.getProperty("app.environment"))
            assertEquals("jdbc:postgresql://db.example:5432/english", env.getProperty("spring.datasource.url"))
            assertEquals(dbCredential, env.getProperty("spring.datasource.password"))
            assertEquals("redis.example", env.getProperty("spring.data.redis.host"))
            assertEquals(redisCredential, env.getProperty("spring.data.redis.password"))
            assertEquals("https://storage.example", env.getProperty("app.minio.endpoint"))
            assertEquals("test-user", env.getProperty("app.minio.access-key"))
            assertEquals(storageCredential, env.getProperty("app.minio.secret-key"))
        }
    }
}
