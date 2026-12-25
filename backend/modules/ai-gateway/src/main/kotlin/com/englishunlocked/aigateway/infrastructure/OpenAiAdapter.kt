package com.englishunlocked.aigateway.infrastructure

import com.englishunlocked.aigateway.application.ModelRoute
import io.github.resilience4j.circuitbreaker.CircuitBreaker
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig
import io.github.resilience4j.core.IntervalFunction
import io.github.resilience4j.retry.Retry
import io.github.resilience4j.retry.RetryConfig
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import tools.jackson.databind.json.JsonMapper
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpTimeoutException
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

internal data class Completion(
    val content: String,
    val input: Int,
    val output: Int,
)

class OpenAiAdapter(
    private val endpoint: URI,
    private val apiKey: String,
    private val timeout: Duration,
    breakerThreshold: Int,
) {
    private val client = HttpClient.newBuilder().connectTimeout(timeout).build()
    private val json = JsonMapper.builder().build()
    private val breaker =
        CircuitBreaker.of(
            "openai",
            CircuitBreakerConfig
                .custom()
                .slidingWindowSize(breakerThreshold)
                .minimumNumberOfCalls(breakerThreshold)
                .failureRateThreshold(ALL_FAILED_PERCENT)
                .recordExceptions(IOException::class.java)
                .build(),
        )
    private val retry =
        Retry.of(
            "openai",
            RetryConfig
                .custom<Completion>()
                .maxAttempts(MAX_ATTEMPTS)
                .intervalFunction(IntervalFunction.ofExponentialBackoff(INITIAL_DELAY_MS, 2.0))
                .retryExceptions(IOException::class.java)
                .build(),
        )

    fun complete(
        route: ModelRoute,
        prompt: String,
    ): String = generate(route, prompt).content

    internal fun generate(
        route: ModelRoute,
        prompt: String,
        userContent: String? = null,
    ): Completion {
        require(route.provider.equals("openai", ignoreCase = true))
        check(apiKey.isNotBlank()) { "Missing OpenAI key" }
        val messages =
            buildList {
                add(mapOf("role" to "system", "content" to prompt))
                userContent?.let { add(mapOf("role" to "user", "content" to it)) }
            }
        val body = json.writeValueAsString(mapOf("model" to route.model, "messages" to messages))
        val request =
            HttpRequest
                .newBuilder(endpoint)
                .timeout(timeout)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build()
        return breaker.executeCallable { retry.executeCallable { send(request) } }
    }

    // Trên JVM 21, timeout của request có thể hết hiệu lực sau khi nhận header.
    private fun awaitResponse(request: HttpRequest): HttpResponse<String> {
        val pending = client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
        return try {
            pending.awaitBody()
        } catch (expired: TimeoutException) {
            pending.cancel(true)
            throw HttpTimeoutException("OpenAI response timed out").apply { initCause(expired) }
        } catch (interrupted: InterruptedException) {
            pending.cancel(true)
            Thread.currentThread().interrupt()
            throw interrupted
        }
    }

    // Retry và circuit breaker cần nhận đúng lỗi I/O gốc.
    private fun CompletableFuture<HttpResponse<String>>.awaitBody(): HttpResponse<String> =
        try {
            get(timeout.toNanos(), TimeUnit.NANOSECONDS)
        } catch (failed: ExecutionException) {
            throw failed.cause ?: failed
        }

    private fun send(request: HttpRequest): Completion {
        val response = awaitResponse(request)
        val status = HttpStatusCode.valueOf(response.statusCode())
        if (status == HttpStatus.TOO_MANY_REQUESTS || status.is5xxServerError) throw IOException("OpenAI HTTP $status")
        check(status == HttpStatus.OK) { "OpenAI HTTP $status" }
        val root = json.readTree(response.body())
        val usage = root.path("usage")
        val content = root.at("/choices/0/message/content")
        val input = usage.path("prompt_tokens").asInt(-1)
        val output = usage.path("completion_tokens").asInt(-1)
        check(content.isString && input >= 0 && output >= 0) { "Invalid completion" }
        return Completion(content.asString(), input, output)
    }

    private companion object {
        const val ALL_FAILED_PERCENT = 100f
        const val MAX_ATTEMPTS = 3
        const val INITIAL_DELAY_MS = 100L
    }
}
