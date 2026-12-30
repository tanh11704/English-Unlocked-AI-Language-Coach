package com.englishunlocked.architecture

import com.englishunlocked.EnglishUnlockedApplication
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.springframework.boot.builder.SpringApplicationBuilder
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path

/**
 * C4: api/API_SPEC.yaml must stay byte-for-byte in sync with SpringDoc 3.x /v3/api-docs.yaml.
 */
class OpenApiSpecSyncTest {
    private fun findRepoRoot(): Path {
        var dir = Path.of("").toAbsolutePath()
        while (!Files.isRegularFile(dir.resolve("settings.gradle.kts"))) {
            dir = requireNotNull(dir.parent) { "Cannot locate repository root containing settings.gradle.kts" }
        }
        return dir
    }

    private fun normalize(text: String): String = text.replace("\r\n", "\n").trimEnd() + "\n"

    @Test
    fun `C4 api API_SPEC yaml matches live SpringDoc v3 api-docs yaml`() {
        val liveYaml =
            SpringApplicationBuilder(EnglishUnlockedApplication::class.java)
                .run(
                    "--server.port=0",
                    "--server.address=127.0.0.1",
                    "--spring.profiles.active=test",
                    "--spring.autoconfigure.exclude=" +
                        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
                    "--springdoc.api-docs.enabled=true",
                    "--springdoc.api-docs.version=OPENAPI_3_0",
                    "--springdoc.writer-with-order-by-keys=false",
                    "--springdoc.swagger-ui.enabled=false",
                    // Exclude ArchUnit negative fixture controllers living on the :app test classpath.
                    "--springdoc.packages-to-exclude=com.englishunlocked.architecture.fixtures",
                ).use { context ->
                    val port = context.environment.getRequiredProperty("local.server.port")
                    val request =
                        HttpRequest
                            .newBuilder(URI.create("http://127.0.0.1:$port/v3/api-docs.yaml"))
                            .GET()
                            .build()
                    HttpClient.newHttpClient().use { client ->
                        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
                        response.statusCode() shouldBe 200
                        response.body()
                    }
                }

        val specPath = findRepoRoot().resolve("api/API_SPEC.yaml")
        val committedYaml = Files.readString(specPath)
        val liveNorm = normalize(liveYaml)
        val committedNorm = normalize(committedYaml)
        if (liveNorm != committedNorm) {
            val liveLines = liveNorm.lines()
            val committedLines = committedNorm.lines()
            val diffIndex =
                liveLines.indices
                    .zip(committedLines.indices)
                    .firstOrNull { (i, j) -> liveLines[i] != committedLines[j] }
                    ?.first ?: minOf(liveLines.size, committedLines.size)
            val liveLine = liveLines.getOrNull(diffIndex)
            val committedLine = committedLines.getOrNull(diffIndex)
            error(
                "C4 violation: api/API_SPEC.yaml is out of sync with SpringDoc — run 'make gen-openapi'. " +
                    "First diff at line ${diffIndex + 1}: live=<$liveLine> committed=<$committedLine>",
            )
        }
    }
}
