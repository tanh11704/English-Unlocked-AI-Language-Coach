package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import com.jayway.jsonpath.JsonPath
import io.kotest.matchers.shouldBe
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class LogoutIT(
    @Autowired private val mvc: MockMvc,
    @Autowired private val mail: RecordingMailSender,
) {
    private class Session(
        val email: String,
        val access: String,
        val refresh: String,
    )

    private fun send(
        path: String,
        body: String,
    ) = mvc
        .post("/api/v1/auth/$path") {
            contentType = MediaType.APPLICATION_JSON
            content = body
        }.andReturn()
        .response

    private fun session(
        email: String,
        response: MockHttpServletResponse,
    ): Session {
        response.status shouldBe 200
        val tokens = JsonPath.parse(response.contentAsString)
        return Session(email, tokens.read("$.accessToken"), tokens.read("$.refreshToken"))
    }

    private fun register(): Session {
        val email = "logout-${UUID.randomUUID()}@example.com"
        val start = send("registrations", """{"email":"$email","password":"mat khau 123","displayName":"An"}""")
        start.status shouldBe 202
        val id = JsonPath.read<String>(start.contentAsString, "$.registrationId")
        await().atMost(Duration.ofSeconds(5)).until { mail.textsTo(email).isNotEmpty() }
        return session(email, send("registrations/$id/verification", """{"code":"${mail.lastCodeFor(email)}"}"""))
    }

    private fun login(email: String) = session(email, send("login", """{"email":"$email","password":"mat khau 123"}"""))

    private fun refresh(device: Session) = send("refresh", """{"refreshToken":"${device.refresh}"}""")

    private fun logout(device: Session) = send("logout", """{"refreshToken":"${device.refresh}"}""")

    private fun logoutAll(device: Session) =
        mvc
            .post("/api/v1/auth/logout-all") {
                header("Authorization", "Bearer ${device.access}")
            }.andReturn()
            .response

    @Test
    fun logoutRevokesOnlyCurrentFamily() {
        val device = register()
        val other = login(device.email)
        logout(device).status shouldBe 204
        refresh(device).status shouldBe 401
        refresh(other).status shouldBe 200
    }

    @Test
    fun repeatedLogoutAlsoRevokesRotatedSuccessor() {
        val device = register()
        val next = session(device.email, refresh(device))
        logout(device).status shouldBe 204
        logout(device).status shouldBe 204
        refresh(next).status shouldBe 401
    }

    @Test
    fun logoutAllIsScopedToJwtOwner() {
        val device = register()
        val other = login(device.email)
        val unrelated = register()
        logoutAll(device).status shouldBe 204
        refresh(device).status shouldBe 401
        refresh(other).status shouldBe 401
        refresh(unrelated).status shouldBe 200
    }

    @Test
    fun logoutAllRequiresAuthentication() {
        mvc.post("/api/v1/auth/logout-all").andExpect {
            status { isUnauthorized() }
            content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
            jsonPath("$.errorCode") { value("UNAUTHENTICATED") }
        }
    }

    @Test
    fun logoutAllLeavesNoRefreshableSuccessorDuringRotation() {
        val device = register()
        val barrier = CyclicBarrier(2)
        Executors.newFixedThreadPool(2).use { pool ->
            val rotation =
                pool.submit<MockHttpServletResponse> {
                    barrier.await(5, TimeUnit.SECONDS)
                    refresh(device)
                }
            val revoke =
                pool.submit<Int> {
                    barrier.await(5, TimeUnit.SECONDS)
                    logoutAll(device).status
                }
            revoke.get(10, TimeUnit.SECONDS) shouldBe 204
            val response = rotation.get(10, TimeUnit.SECONDS)
            if (response.status == 200) {
                refresh(session(device.email, response)).status shouldBe 401
            } else {
                response.status shouldBe 401
            }
            refresh(device).status shouldBe 401
        }
    }
}
