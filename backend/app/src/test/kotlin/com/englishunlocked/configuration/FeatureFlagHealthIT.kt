package com.englishunlocked.configuration

import com.englishunlocked.auth.AuthTestConfig
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.core.env.Environment
import org.springframework.test.context.ActiveProfiles
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "server.address=127.0.0.1",
        "spring.data.redis.host=redis.invalid",
        "spring.data.redis.password=",
        "management.endpoint.health.show-components=always",
    ],
)
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class FeatureFlagHealthIT(
    @Autowired private val environment: Environment,
) {
    @Test
    fun healthStaysUpWhenRedisIsUnreachable() {
        val port = environment.getRequiredProperty("local.server.port")
        val request =
            HttpRequest
                .newBuilder(URI.create("http://127.0.0.1:$port/actuator/health"))
                .timeout(Duration.ofSeconds(10))
                .build()
        val response = HttpClient.newHttpClient().use { it.send(request, HttpResponse.BodyHandlers.ofString()) }
        val health = JsonMapper().readTree(response.body())
        health.at("/components/db/status").asString() shouldBe "UP"
        response.statusCode() shouldBe 200
        health.path("status").asString() shouldBe "UP"
    }
}
