package com.englishunlocked.flags

import com.englishunlocked.platform.flags.FlagStore
import org.springframework.jdbc.core.JdbcTemplate

class JdbcFlagStore(
    private val db: JdbcTemplate,
) : FlagStore {
    override fun readJson(key: String): String =
        requireNotNull(
            db.queryForObject("select value::text from infra.feature_flag where key = ?", String::class.java, key),
        )
}
