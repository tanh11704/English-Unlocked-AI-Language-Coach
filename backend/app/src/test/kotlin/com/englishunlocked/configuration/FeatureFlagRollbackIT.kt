package com.englishunlocked.configuration

import com.englishunlocked.auth.AuthTestConfig
import com.englishunlocked.platform.flags.FeatureFlags
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import org.testcontainers.containers.GenericContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers

@Testcontainers
@SpringBootTest(properties = ["spring.data.redis.password="])
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class FeatureFlagRollbackIT(
    @Autowired private val db: JdbcTemplate,
    @Autowired private val tx: TransactionTemplate,
    @Autowired private val flags: FeatureFlags,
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

    @Test
    fun rolledBackFlagIsNeverVisibleToNextReader() {
        val key = "flex_talk.voice"
        tx.executeWithoutResult { transaction ->
            db.update("update infra.feature_flag set value = 'true', updated_at = now() where key = ?", key) shouldBe 1
            flags.enabled(key) shouldBe true
            transaction.setRollbackOnly()
        }
        db.queryForObject("select value::text from infra.feature_flag where key = ?", String::class.java, key) shouldBe
            "false"
        flags.enabled(key) shouldBe false
    }

    @Test
    fun lateCommitDoesNotOverwriteNewerCacheValue() {
        val key = "realtime.enabled"
        val writer =
            TransactionTemplate(requireNotNull(tx.transactionManager)).apply {
                propagationBehavior = TransactionDefinition.PROPAGATION_REQUIRES_NEW
            }

        fun cachedValue() = redis.execInContainer("redis-cli", "--raw", "GET", "feature_flag:$key").stdout.trim()

        tx.executeWithoutResult {
            flags.enabled(key) shouldBe false
            writer.executeWithoutResult {
                db.update(
                    "update infra.feature_flag set value = 'true', updated_at = now() where key = ?",
                    key,
                ) shouldBe
                    1
                flags.enabled(key) shouldBe true
            }
            cachedValue() shouldBe "true"
        }

        db.queryForObject("select value::text from infra.feature_flag where key = ?", String::class.java, key) shouldBe
            "true"
        cachedValue() shouldBe "true"
        flags.enabled(key) shouldBe true
    }
}
