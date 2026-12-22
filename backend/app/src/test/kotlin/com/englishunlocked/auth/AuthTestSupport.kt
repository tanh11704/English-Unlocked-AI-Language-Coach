package com.englishunlocked.auth

import jakarta.mail.internet.MimeMessage
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.mail.MailSendException
import org.springframework.mail.javamail.JavaMailSenderImpl
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList

const val TEST_JWT_SECRET = "test-jwt-secret-0123456789abcdef0123456789abcdef"
const val TEST_CODE_KEY = "test-code-hmac-key-0123456789abcdef0123456789ab"

class TestClock(
    @Volatile var now: Instant,
) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId?): Clock = this

    override fun instant(): Instant = now

    fun advanceSeconds(seconds: Long) {
        now = now.plusSeconds(seconds)
    }
}

/** Bắt thư thay vì gửi SMTP; địa chỉ bắt đầu bằng "fail" giả lập SMTP lỗi. */
class RecordingMailSender : JavaMailSenderImpl() {
    val sent = CopyOnWriteArrayList<MimeMessage>()

    override fun doSend(
        mimeMessages: Array<out MimeMessage>,
        originalMessages: Array<out Any>?,
    ) {
        mimeMessages.forEach { m ->
            if (m.allRecipients.any { it.toString().startsWith("fail") }) throw MailSendException("smtp down")
            sent += m
        }
    }

    fun textsTo(address: String): List<String> =
        sent.filter { m -> m.allRecipients.any { it.toString() == address } }.map { bodyOf(it) }

    fun lastCodeFor(address: String): String =
        textsTo(address).lastNotNullOf { Regex("\\b(\\d{6})\\b").find(it)?.groupValues?.get(1) }

    private fun bodyOf(m: MimeMessage): String =
        when (val c = m.content) {
            is String -> c
            is jakarta.mail.Multipart -> (0 until c.count).joinToString("\n") { c.getBodyPart(it).content.toString() }
            else -> c.toString()
        }

    private fun <T, R : Any> List<T>.lastNotNullOf(f: (T) -> R?): R = asReversed().firstNotNullOf(f)
}

@TestConfiguration(proxyBeanMethods = false)
class AuthTestConfig {
    @Bean
    @ServiceConnection
    fun postgres(): PostgreSQLContainer =
        PostgreSQLContainer(DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"))

    @Bean
    @Primary
    fun testClock(): TestClock = TestClock(Instant.parse("2026-12-22T02:00:00Z"))

    @Bean
    @Primary
    fun recordingMailSender(): RecordingMailSender = RecordingMailSender()
}

const val AUTH_PROP_JWT = "app.auth.jwt-secret=$TEST_JWT_SECRET"
const val AUTH_PROP_CODE = "app.auth.code-hmac-key=$TEST_CODE_KEY"
