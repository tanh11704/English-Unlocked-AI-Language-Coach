package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.application.ModelRoute
import com.englishunlocked.aigateway.infrastructure.OpenAiAdapter
import com.sun.net.httpserver.HttpServer
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpTimeoutException
import java.time.Duration
import java.util.concurrent.atomic.AtomicInteger

@Timeout(10)
class OpenAiAdapterTest {
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val calls = AtomicInteger()
    private val route = ModelRoute("openai", "fixture-model")

    private fun adapter(
        status: Int,
        breakerThreshold: Int = 5,
    ): OpenAiAdapter {
        server.createContext("/") { exchange ->
            calls.incrementAndGet()
            exchange.requestBody.readAllBytes()
            if (status != 0) {
                val body =
                    """
                    {"choices":[{"message":{"content":"ok"}}],
                    "usage":{"prompt_tokens":8,"completion_tokens":3}}
                    """.trimIndent()
                        .toByteArray()
                exchange.sendResponseHeaders(status, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }
        server.start()
        return OpenAiAdapter(
            URI.create("http://127.0.0.1:${server.address.port}/v1/chat/completions"),
            "fixture-key",
            Duration.ofMillis(500),
            breakerThreshold,
        )
    }

    @AfterEach
    fun stop() = server.stop(0)

    @Test
    fun returnsCompletion() {
        adapter(200).complete(route, "fixture") shouldBe "ok"
        calls.get() shouldBe 1
    }

    @Test
    fun retriesTwiceOnUnavailable() {
        val provider = adapter(503)
        val result = runCatching { provider.complete(route, "fixture") }
        calls.get() shouldBe 3
        result.isFailure shouldBe true
    }

    @Test
    fun openCircuitBlocksNextCall() {
        val provider = adapter(503, breakerThreshold = 1)
        runCatching { provider.complete(route, "fixture") }
        val before = calls.get()
        val failure = runCatching { provider.complete(route, "fixture") }.exceptionOrNull()
        failure?.javaClass?.simpleName shouldBe "CallNotPermittedException"
        calls.get() shouldBe before
    }

    @Test
    fun timesOutOnStalledResponse() {
        val provider = adapter(0)
        val failure = runCatching { provider.complete(route, "fixture") }.exceptionOrNull()
        (failure is HttpTimeoutException) shouldBe true
    }
}
