package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.post
import java.time.Duration
import java.util.UUID

/**
 * Thiết kế A: id thật và id giả (email đã có tài khoản) phản hồi giống hệt nhau
 * về status, header và body qua register, verify sai, verify quá 5 lần và resend.
 */
@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class RegistrationEnumerationIT(
    @Autowired private val mvc: MockMvc,
    @Autowired private val clock: TestClock,
    @Autowired private val mail: RecordingMailSender,
) {
    private val uuid = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    private lateinit var owner: String
    private lateinit var fresh: String

    data class Snapshot(
        val status: Int,
        val headers: Map<String, List<String>>,
        val body: String,
    )

    private fun MvcResult.snapshot() =
        Snapshot(
            response.status,
            response.headerNames
                .filterNot { it.equals("Date", ignoreCase = true) }
                .associateWith { response.getHeaders(it) },
            response.contentAsString.replace(uuid, "<id>"),
        )

    private fun register(
        email: String,
        password: String = "mat khau 123",
    ) = mvc
        .post("/api/v1/auth/registrations") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"email":"$email","password":"$password","displayName":"An"}"""
        }.andReturn()

    private fun idOf(result: MvcResult): String {
        withClue("register phải trả 202 kèm registrationId") { result.response.status shouldBe 202 }
        return requireNotNull(uuid.find(result.response.contentAsString)) { "thiếu registrationId" }.value
    }

    private fun verify(
        id: String,
        code: String,
    ) = mvc
        .post("/api/v1/auth/registrations/$id/verification") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"code":"$code"}"""
        }.andReturn()

    private fun resend(id: String) = mvc.post("/api/v1/auth/registrations/$id/resend").andReturn()

    private fun wrongCodeFor(email: String) =
        if (runCatching { mail.lastCodeFor(email) }.getOrNull() ==
            "000000"
        ) {
            "000001"
        } else {
            "000000"
        }

    @BeforeEach
    fun ownerHasVerifiedAccount() {
        val suffix = UUID.randomUUID().toString().take(8)
        owner = "owner-$suffix@example.com"
        fresh = "fresh-$suffix@example.com"
        val id = idOf(register(owner))
        await().atMost(Duration.ofSeconds(5)).until { mail.textsTo(owner).isNotEmpty() }
        verify(id, mail.lastCodeFor(owner)).response.status shouldBe 200
        clock.advanceSeconds(120)
    }

    @Test
    fun `should answer register identically for new and existing email`() {
        val real = register(fresh)
        val decoy = register(owner)

        real.response.status shouldBe 202
        real.snapshot() shouldBe decoy.snapshot()
    }

    @Test
    fun `should send code to new email and already-registered mail to owner`() {
        register(fresh)
        register(owner)

        await().atMost(Duration.ofSeconds(5)).until { mail.textsTo(fresh).size == 1 && mail.textsTo(owner).size == 2 }
        mail.textsTo(owner).last().contains(Regex("\\b\\d{6}\\b")) shouldBe false
    }

    @Test
    fun `should answer a wrong code identically`() {
        val realId = idOf(register(fresh))
        val decoyId = idOf(register(owner))

        val real = verify(realId, wrongCodeFor(fresh))
        val decoy = verify(decoyId, "000000")

        real.response.status shouldBe 400
        real.snapshot() shouldBe decoy.snapshot()
    }

    @Test
    fun `should answer the fifth and sixth wrong guesses identically`() {
        val realId = idOf(register(fresh))
        val decoyId = idOf(register(owner))
        val wrong = wrongCodeFor(fresh)
        repeat(4) {
            verify(realId, wrong)
            verify(decoyId, "000000")
        }

        verify(realId, wrong).snapshot() shouldBe verify(decoyId, "000000").snapshot()
        val real6 = verify(realId, wrong)
        real6.snapshot() shouldBe verify(decoyId, "000000").snapshot()
        real6.response.contentAsString.contains("IDENTITY_VERIFICATION_CODE_EXHAUSTED") shouldBe true
    }

    @Test
    fun `should answer resend identically when too soon and when allowed`() {
        val realId = idOf(register(fresh))
        val decoyId = idOf(register(owner))

        val tooSoonReal = resend(realId)
        val tooSoonDecoy = resend(decoyId)
        tooSoonReal.response.status shouldBe 429
        tooSoonReal.snapshot() shouldBe tooSoonDecoy.snapshot()

        clock.advanceSeconds(60)
        val okReal = resend(realId)
        okReal.response.status shouldBe 202
        okReal.snapshot() shouldBe resend(decoyId).snapshot()
    }

    @Test
    fun `should keep the registration when the mail server fails`() {
        val failing = "fail-${UUID.randomUUID().toString().take(8)}@example.com"

        val result = register(failing)

        result.response.status shouldBe 202
        // Lượt đăng ký đã được lưu: verify sai trả 400 chứ không phải 404
        verify(idOf(result), "000000").response.status shouldBe 400
        mail.textsTo(failing) shouldHaveSize 0
    }

    // Bổ sung (N1): đăng ký bằng mật khẩu tự chọn rồi đăng nhập không được lộ email đã có tài khoản
    private fun login(
        email: String,
        password: String,
    ) = mvc
        .post("/api/v1/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"email":"$email","password":"$password"}"""
        }.andReturn()

    @Test
    fun `should answer login identically after registering with the same password for new and existing email`() {
        val attackerPassword = "mat khau ke do tham"
        register(fresh, attackerPassword).response.status shouldBe 202
        register(owner, attackerPassword).response.status shouldBe 202

        val real = login(fresh, attackerPassword)
        val existing = login(owner, attackerPassword)

        real.response.status shouldBe 401
        real.response.contentAsString.contains("IDENTITY_INVALID_CREDENTIALS") shouldBe true
        real.snapshot() shouldBe existing.snapshot()
    }
}
