package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import com.englishunlocked.identity.application.RegistrationMailOutbox
import io.kotest.matchers.ints.shouldBeInRange
import io.kotest.matchers.longs.shouldBeInRange
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationContext
import org.springframework.context.annotation.Import
import org.springframework.core.env.Environment
import org.springframework.scheduling.concurrent.ExecutorConfigurationSupport
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
import org.springframework.test.context.ActiveProfiles
import java.util.concurrent.ThreadPoolExecutor

/** T2: SMTP có timeout; thư chạy trên executor riêng có giới hạn, đầy thì bỏ (không chạy trên thread request). */
@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class MailDeliveryConfigIT(
    @Autowired private val environment: Environment,
    @Autowired private val context: ApplicationContext,
) {
    @Test
    fun `should bound every SMTP wait to at most 10 seconds`() {
        for (key in listOf("connectiontimeout", "timeout", "writetimeout")) {
            environment
                .getProperty("spring.mail.properties.mail.smtp.$key")
                .shouldNotBeNull()
                .toLong() shouldBeInRange 1L..10_000L
        }
    }

    @Test
    fun `should send mail on a dedicated bounded executor that rejects instead of running on the caller`() {
        val executor = context.getBean("registrationMailExecutor").shouldBeInstanceOf<ThreadPoolTaskExecutor>()

        executor.queueCapacity shouldBeInRange 1..1_000
        executor.maxPoolSize shouldBeInRange 1..8
        (executor.threadPoolExecutor.rejectedExecutionHandler is ThreadPoolExecutor.CallerRunsPolicy) shouldBe false

        val outbox = context.getBean(RegistrationMailOutbox::class.java)
        val field = outbox.javaClass.getDeclaredField("executor").apply { isAccessible = true }
        field.get(outbox) shouldBeSameInstanceAs executor
    }

    @Test
    fun `should keep the default applicationTaskExecutor`() {
        context.containsBean("applicationTaskExecutor") shouldBe true
    }

    @Test
    fun `should wait up to 20 seconds for queued mails when the app shuts down`() {
        val executor = context.getBean("registrationMailExecutor").shouldBeInstanceOf<ThreadPoolTaskExecutor>()

        fun field(name: String) =
            ExecutorConfigurationSupport::class.java
                .getDeclaredField(name)
                .apply { isAccessible = true }
                .get(executor)

        field("waitForTasksToCompleteOnShutdown") shouldBe true
        field("awaitTerminationMillis") shouldBe 20_000L
    }
}
