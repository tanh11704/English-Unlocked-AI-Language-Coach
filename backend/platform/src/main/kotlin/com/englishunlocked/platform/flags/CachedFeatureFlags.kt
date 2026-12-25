package com.englishunlocked.platform.flags

import org.springframework.dao.DataAccessException
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.script.RedisScript
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.Duration

private val CACHE_TTL = Duration.ofMinutes(1)

// Redis 7: compare and replace a malformed entry without overwriting another reader's repair.
private val REPAIR_CACHE =
    RedisScript.of(
        """
        if redis.call('GET', KEYS[1]) ~= ARGV[1] then return 0 end
        redis.call('SET', KEYS[1], ARGV[2], 'EX', ARGV[3])
        return 1
        """.trimIndent(),
        Long::class.javaObjectType,
    )

fun interface FlagStore {
    fun readJson(key: String): String
}

class CachedFeatureFlags(
    private val store: FlagStore,
    private val redis: StringRedisTemplate,
) : FeatureFlags {
    override fun enabled(key: String): Boolean = read(key) { it.toBooleanStrictOrNull() }

    override fun pronunciationProvider(): String =
        read("pron.provider") {
            when (it) {
                "\"none\"" -> "none"
                "\"azure\"" -> "azure"
                else -> null
            }
        }

    private fun <T : Any> read(
        key: String,
        decode: (String) -> T?,
    ): T {
        val cacheKey = "feature_flag:$key"
        val cached = withCache { redis.opsForValue().get(cacheKey) }
        cached?.let(decode)?.let { return it }
        val json = store.readJson(key)
        val value = requireNotNull(decode(json)) { "Invalid feature flag: $key" }
        cacheAfterCommit(cacheKey, json, cached)
        return value
    }

    private fun cacheAfterCommit(
        cacheKey: String,
        json: String,
        invalidEntry: String?,
    ) {
        fun publish() {
            withCache {
                if (invalidEntry == null) {
                    redis.opsForValue().setIfAbsent(cacheKey, json, CACHE_TTL)
                } else {
                    redis.execute(REPAIR_CACHE, listOf(cacheKey), invalidEntry, json, CACHE_TTL.seconds.toString())
                }
            }
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                object : TransactionSynchronization {
                    override fun afterCommit() = publish()
                },
            )
        } else {
            publish()
        }
    }

    private fun <T> withCache(action: () -> T): T? =
        try {
            action()
        } catch (_: DataAccessException) {
            // Redis is optional. PostgreSQL remains authoritative.
            null
        }
}
