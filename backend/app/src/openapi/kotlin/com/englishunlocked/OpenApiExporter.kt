package com.englishunlocked

import org.springframework.boot.builder.SpringApplicationBuilder
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.security.SecureRandom
import java.util.Base64

private const val SECRET_BYTES = 48

private fun ephemeralSecret(): String {
    val bytes = ByteArray(SECRET_BYTES)
    SecureRandom().nextBytes(bytes)
    return Base64.getEncoder().encodeToString(bytes)
}

fun exportOpenApiYaml(): String =
    SpringApplicationBuilder(EnglishUnlockedApplication::class.java)
        .run(
            "--server.port=0",
            "--server.address=127.0.0.1",
            "--spring.profiles.active=test",
            "--spring.autoconfigure.exclude=" +
                "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
            "--app.auth.jwt-secret=${ephemeralSecret()}",
            "--app.auth.code-hmac-key=${ephemeralSecret()}",
            "--springdoc.api-docs.enabled=true",
            "--springdoc.api-docs.version=OPENAPI_3_0",
            "--springdoc.writer-with-order-by-keys=false",
            "--springdoc.swagger-ui.enabled=false",
        ).use { context ->
            val port = context.environment.getRequiredProperty("local.server.port")
            val request =
                HttpRequest
                    .newBuilder(URI.create("http://127.0.0.1:$port/v3/api-docs.yaml"))
                    .GET()
                    .build()
            HttpClient.newHttpClient().use { client ->
                val response = client.send(request, HttpResponse.BodyHandlers.ofString())
                check(response.statusCode() == 200) {
                    "Expected HTTP 200 from /v3/api-docs.yaml, got ${response.statusCode()}"
                }
                response.body().replace("\r\n", "\n").trimEnd() + "\n"
            }
        }

fun main(args: Array<String>) {
    require(args.size == 1) { "Usage: OpenApiExporterKt <output-path>" }
    val target = Path.of(args[0])
    target.parent?.let(Files::createDirectories)
    Files.writeString(target, exportOpenApiYaml())
}
