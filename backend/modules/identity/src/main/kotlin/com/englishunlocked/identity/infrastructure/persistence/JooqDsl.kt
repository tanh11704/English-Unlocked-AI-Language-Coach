package com.englishunlocked.identity.infrastructure.persistence

import org.jooq.DSLContext
import org.springframework.beans.factory.ObjectProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** Lấy DSLContext khi dùng, để context vẫn khởi động khi không có DataSource (vd ObservabilityTest). */
fun interface JooqDsl {
    fun get(): DSLContext
}

@Configuration(proxyBeanMethods = false)
class JooqDslConfig {
    @Bean
    fun identityJooqDsl(provider: ObjectProvider<DSLContext>): JooqDsl = JooqDsl { provider.getObject() }
}
