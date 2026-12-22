package com.englishunlocked.identity.infrastructure.security

import org.jooq.DSLContext
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.InitializingBean
import org.springframework.beans.factory.ObjectProvider
import org.springframework.core.env.Environment
import org.springframework.stereotype.Component

/** Dừng khởi động khi bí mật không hợp lệ, hoặc khi môi trường triển khai thiếu DataSource. */
@Component
class AuthStartupCheck(
    private val environment: Environment,
    private val dsl: ObjectProvider<DSLContext>,
) : InitializingBean {
    override fun afterPropertiesSet() {
        val profiles = environment.activeProfiles.toSet()
        val problems =
            AuthSecrets
                .problems(
                    profiles,
                    environment.getProperty(AuthSecrets.JWT_PROPERTY),
                    environment.getProperty(AuthSecrets.CODE_PROPERTY),
                ).toMutableList()
        if (profiles.any { it in DEPLOYED_PROFILES } && dsl.getIfAvailable() == null) {
            problems += "Thiếu DataSource (DSLContext) ở profile ${profiles.sorted()}"
        }
        if (environment.getProperty(MAIL_HOST_PROPERTY).isNullOrBlank()) {
            if (PROD in profiles) {
                problems += "Thiếu biến môi trường SPRING_MAIL_HOST ($MAIL_HOST_PROPERTY) ở profile prod"
            } else {
                log.warn("Chưa cấu hình {}; thư xác thực sẽ không được gửi", MAIL_HOST_PROPERTY)
            }
        }
        check(problems.isEmpty()) { "Cấu hình xác thực không hợp lệ: ${problems.joinToString("; ")}" }
    }

    private val log = LoggerFactory.getLogger(javaClass)

    private companion object {
        const val PROD = "prod"
        const val MAIL_HOST_PROPERTY = "spring.mail.host"
        val DEPLOYED_PROFILES = setOf(PROD, "dev")
    }
}
