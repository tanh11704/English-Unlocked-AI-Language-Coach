package com.englishunlocked.flags

import com.englishunlocked.platform.flags.CachedFeatureFlags
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration
import org.springframework.context.annotation.Import
import javax.sql.DataSource

@AutoConfiguration(after = [DataSourceAutoConfiguration::class])
@ConditionalOnBean(DataSource::class)
@Import(JdbcFlagStore::class, CachedFeatureFlags::class)
class FeatureFlagsAutoConfiguration
