package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.application.ModelRoute
import com.englishunlocked.aigateway.infrastructure.OpenAiAdapter
import com.englishunlocked.aigateway.infrastructure.RecordedProvider
import com.englishunlocked.aigateway.infrastructure.UsageRecorder
import com.sun.net.httpserver.HttpServer
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.assertThrows
import java.io.IOException
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpTimeoutException
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class GatewayFailureTest {
    private val route =
        ModelRoute("openai", "fixture", """{"input_usd_per_million":3,"output_usd_per_million":6}""")

    @Test
    @Timeout(10)
    fun timesOutAfterPartialBody() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        server.createContext("/") { exchange ->
            exchange.requestBody.readAllBytes()
            val body =
                """
                {"choices":[{"message":{"content":"ok"}}],
                "usage":{"prompt_tokens":8,"completion_tokens":3}}
                """.trimIndent().toByteArray()
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { stream ->
                stream.write(body, 0, 1)
                stream.flush()
                started.countDown()
                release.await(3, TimeUnit.SECONDS)
                stream.write(body, 1, body.size - 1)
            }
        }
        server.start()
        try {
            val endpoint = URI.create("http://127.0.0.1:${server.address.port}/")
            val adapter = OpenAiAdapter(endpoint, "fixture", Duration.ofMillis(500), 5)
            assertThrows<HttpTimeoutException> { adapter.complete(route, "fixture") }
            started.count shouldBe 0L
        } finally {
            release.countDown()
            server.stop(0)
        }
    }

    @Test
    fun preservesProviderFailureWhenRecordingFails() {
        val adapter = mockk<OpenAiAdapter>()
        val recorder = mockk<UsageRecorder>()
        val providerFailure = IOException("provider unavailable")
        val recordingFailure = IllegalStateException("usage insert failed")
        every { adapter.generate(route, any(), any()) } throws providerFailure
        every { recorder.record(any(), any(), any()) } throws recordingFailure
        val provider = RecordedProvider(adapter, recorder)
        val request = AiRequest(AiTask.GRAMMAR_CORRECT, "fixture/v1")

        val failure = assertThrows<IOException> { provider.execute(route, request) }

        failure shouldBe providerFailure
        failure.suppressed.toList() shouldBe listOf(recordingFailure)
    }
}
