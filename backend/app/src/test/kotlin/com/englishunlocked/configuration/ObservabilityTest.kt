package com.englishunlocked.configuration

import com.englishunlocked.EnglishUnlockedApplication
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.test.context.TestComponent
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

private const val TRACE = "4bf92f3577b34da6a3ce929d0e0e4736"

@ExtendWith(OutputCaptureExtension::class)
class ObservabilityTest {
    @TestComponent
    @RestController
    class Probe {
        @GetMapping("/test-trace")
        fun currentTrace(): String {
            LoggerFactory
                .getLogger(
                    Probe::class.java,
                ).info("privacy-probe email={} phone={}", "an@example.com", "+84912345678")
            return MDC.get("traceId") ?: "missing"
        }
    }

    private fun request(): String =
        SpringApplicationBuilder(EnglishUnlockedApplication::class.java, Probe::class.java)
            .run(
                "--server.port=0",
                "--server.address=127.0.0.1",
                "--spring.autoconfigure.exclude=" +
                    "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
            ).use { context ->
                val port = context.environment.getRequiredProperty("local.server.port")
                val request =
                    HttpRequest
                        .newBuilder(URI.create("http://127.0.0.1:$port/test-trace"))
                        .header("traceparent", "00-$TRACE-00f067aa0ba902b7-01")
                        .build()
                HttpClient.newHttpClient().use { client ->
                    val response = client.send(request, HttpResponse.BodyHandlers.ofString())
                    response.statusCode() shouldBe 200
                    response.body()
                }
            }

    private fun logLine(output: CapturedOutput): String {
        request()
        return output.out.lineSequence().single { "privacy-probe" in it }
    }

    @Test
    fun masksEmail(output: CapturedOutput) {
        logLine(output) shouldNotContain "an@example.com"
    }

    @Test
    fun masksPhone(output: CapturedOutput) {
        logLine(output) shouldNotContain "84912345678"
    }

    @Test
    fun logsJsonWithTrace(output: CapturedOutput) {
        val line = logLine(output)
        line.trimStart().startsWith("{") shouldBe true
        val event = JsonMapper.builder().build().readTree(line)
        event.path("message").asString() shouldContain "privacy-probe"
        event.path("traceId").asString() shouldBe TRACE
        event.path("spanId").asString().matches(Regex("[0-9a-f]{16}")) shouldBe true
    }

    @Test
    fun continuesW3cTrace() {
        request() shouldBe TRACE
    }
}
