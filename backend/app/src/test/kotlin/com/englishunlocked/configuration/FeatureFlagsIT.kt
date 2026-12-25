package com.englishunlocked.configuration

import com.englishunlocked.auth.AuthTestConfig
import com.englishunlocked.platform.flags.FeatureFlags
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import org.testcontainers.containers.GenericContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers

@Testcontainers
@SpringBootTest(properties = ["spring.data.redis.password="])
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class FeatureFlagsIT(
    @Autowired private val db: JdbcTemplate,
    @Autowired private val tx: TransactionTemplate,
    @Autowired private val services: ObjectProvider<FeatureFlags>,
) {
    companion object {
        @Container
        @JvmStatic
        val redis = GenericContainer("redis:7-alpine").withExposedPorts(6379)

        @DynamicPropertySource
        @JvmStatic
        fun properties(registry: DynamicPropertyRegistry) {
            registry.add("spring.data.redis.host") { redis.host }
            registry.add("spring.data.redis.port") { redis.firstMappedPort }
        }
    }

    private val voice = "flex_talk.voice"
    private val provider = "pron.provider"
    private val cacheKey = "feature_flag:$voice"
    private val flags get() = checkNotNull(services.ifAvailable) { "Missing FeatureFlags service for $scenario" }
    private lateinit var scenario: String

    private fun cli(vararg args: String): String {
        val result = redis.execInContainer("redis-cli", "--raw", *args)
        result.exitCode shouldBe 0
        return result.stdout.trim()
    }

    private fun put(
        key: String,
        json: String,
    ) {
        db.update(
            """
            insert into infra.feature_flag(key, value) values (?, ?::jsonb)
            on conflict (key) do update set value = excluded.value, updated_at = now()
            """.trimIndent(),
            key,
            json,
        )
    }

    @BeforeEach
    fun reset(info: org.junit.jupiter.api.TestInfo) {
        scenario = info.displayName
        cli("FLUSHDB") shouldBe "OK"
    }

    private fun readVoiceAndCommit(checkCache: () -> Unit) {
        try {
            tx.executeWithoutResult {
                put(voice, "true")
                flags.enabled(voice) shouldBe true
                cli("EXISTS", cacheKey) shouldBe "0"
            }
            checkCache()
        } finally {
            put(voice, "false")
        }
    }

    @Test
    fun missFillsRedisForSixtySeconds() {
        readVoiceAndCommit {
            cli("GET", cacheKey) shouldBe "true"
            (cli("TTL", cacheKey).toLong() in 58..60) shouldBe true
        }
    }

    @Test
    @Transactional
    fun hitUsesCachedValue() {
        put(voice, "false")
        cli("SET", cacheKey, "true", "EX", "60") shouldBe "OK"
        flags.enabled(voice) shouldBe true
    }

    @Test
    fun invalidCacheIsRepairedFromPostgres() {
        cli("SET", cacheKey, "invalid") shouldBe "OK"
        flags.enabled(voice) shouldBe false
        cli("GET", cacheKey) shouldBe "false"
        (cli("TTL", cacheKey).toLong() in 58..60) shouldBe true
    }

    @Test
    fun expiryReloadsPostgres() {
        cli("SET", cacheKey, "false") shouldBe "OK"
        cli("EXPIRE", cacheKey, "0") shouldBe "1"
        readVoiceAndCommit { cli("GET", cacheKey) shouldBe "true" }
    }

    @Test
    fun redisFailureFallsBackToPostgres() {
        try {
            cli("ACL", "SETUSER", "default", "-get", "-set") shouldBe "OK"
            readVoiceAndCommit { cli("EXISTS", cacheKey) shouldBe "0" }
        } finally {
            cli("ACL", "SETUSER", "default", "+get", "+set") shouldBe "OK"
        }
    }

    @Test
    fun migrationSeedsTypedDefaults() {
        val values = mutableMapOf<String, String>()
        db.query("select key, value::text from infra.feature_flag") { rs ->
            values[rs.getString(1)] = rs.getString(2)
        }
        val expected =
            mapOf(
                voice to "false",
                "shadowing.audio_upload" to "false",
                "realtime.enabled" to "false",
                provider to "\"none\"",
            )
        values.filterKeys { it in expected } shouldBe expected
    }

    @Test
    @Transactional
    fun acceptsAzure() {
        put(provider, "\"azure\"")
        flags.pronunciationProvider() shouldBe "azure"
    }

    @Test
    @Transactional
    fun rejectsUnknownProvider() {
        put(provider, "\"invalid\"")
        val service = flags
        assertThrows<IllegalArgumentException> { service.pronunciationProvider() }
    }

    @Test
    @Transactional
    fun rejectsStringBoolean() {
        put(voice, "\"true\"")
        val service = flags
        assertThrows<IllegalArgumentException> { service.enabled(voice) }
    }
}
