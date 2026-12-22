package com.englishunlocked.identity.infrastructure.security

import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import io.mockk.mockk
import org.jooq.DSLContext
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.support.StaticListableBeanFactory
import org.springframework.mock.env.MockEnvironment

/** Mục 3 (EUALC-24): prod thiếu SPRING_MAIL_HOST thì không khởi động; profile khác chỉ cảnh báo. */
class AuthStartupCheckTest {
    private val dsl =
        StaticListableBeanFactory()
            .apply {
                addBean(
                    "dsl",
                    mockk<DSLContext>(),
                )
            }.getBeanProvider(DSLContext::class.java)

    private fun environment(
        profile: String,
        mailHost: String? = null,
    ) = MockEnvironment().apply {
        setActiveProfiles(profile)
        setProperty(AuthSecrets.JWT_PROPERTY, "J".repeat(AuthSecrets.MIN_BYTES))
        setProperty(AuthSecrets.CODE_PROPERTY, "C".repeat(AuthSecrets.MIN_BYTES))
        mailHost?.let { setProperty("spring.mail.host", it) }
    }

    @Test
    fun `should refuse to start in prod without mail host and name the variable`() {
        shouldThrow<IllegalStateException> { AuthStartupCheck(environment("prod"), dsl).afterPropertiesSet() }
            .message shouldContain "SPRING_MAIL_HOST"
        shouldThrow<IllegalStateException> { AuthStartupCheck(environment("prod", " "), dsl).afterPropertiesSet() }
            .message shouldContain "SPRING_MAIL_HOST"
    }

    @Test
    fun `should start in prod when mail host is set`() {
        shouldNotThrowAny { AuthStartupCheck(environment("prod", "smtp.example.com"), dsl).afterPropertiesSet() }
    }

    @Test
    fun `should only warn without mail host outside prod`() {
        shouldNotThrowAny { AuthStartupCheck(environment("dev"), dsl).afterPropertiesSet() }
    }
}
