package com.englishunlocked.outbox

import org.jobrunr.spring.autoconfigure.JobRunrAutoConfiguration
import org.jobrunr.spring.autoconfigure.storage.JobRunrSqlStorageAutoConfiguration
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean
import org.springframework.context.annotation.Import
import javax.sql.DataSource

// JobRunr's scheduler needs persistent storage, including when started without a profile.
@AutoConfiguration(after = [JobRunrSqlStorageAutoConfiguration::class])
@ConditionalOnBean(DataSource::class)
@Import(JobRunrAutoConfiguration::class, TransactionalOutbox::class, OutboxDispatcher::class)
class OutboxAutoConfiguration
