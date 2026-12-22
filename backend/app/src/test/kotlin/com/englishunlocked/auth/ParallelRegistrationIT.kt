package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post
import java.time.Duration
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

/** T1: transaction + advisory lock thật qua Spring context: 8 register song song cùng email chỉ gửi 1 thư. */
@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class ParallelRegistrationIT(
    @Autowired private val mvc: MockMvc,
    @Autowired private val mail: RecordingMailSender,
) {
    @Test
    fun `should send exactly one mail for 8 parallel registrations of the same email`() {
        val email = "parallel-${UUID.randomUUID().toString().take(8)}@example.com"
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(8)
        val statuses =
            try {
                (1..8)
                    .map {
                        pool.submit(
                            Callable {
                                start.await()
                                mvc
                                    .post("/api/v1/auth/registrations") {
                                        contentType = MediaType.APPLICATION_JSON
                                        content = """{"email":"$email","password":"mat khau 123","displayName":"An"}"""
                                    }.andReturn()
                                    .response.status
                            },
                        )
                    }.also { start.countDown() }
                    .map { it.get() }
            } finally {
                pool.shutdownNow()
            }

        statuses.toSet() shouldBe setOf(202)
        await().atMost(Duration.ofSeconds(5)).until { mail.textsTo(email).isNotEmpty() }
        Thread.sleep(500) // thư thừa (nếu có) được gửi bất đồng bộ
        mail.textsTo(email) shouldHaveSize 1
    }
}
