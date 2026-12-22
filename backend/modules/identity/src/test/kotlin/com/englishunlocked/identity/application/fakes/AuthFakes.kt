package com.englishunlocked.identity.application.fakes

import com.englishunlocked.identity.application.EmailSendLog
import com.englishunlocked.identity.application.PasswordHasher
import com.englishunlocked.identity.application.PendingRegistrationRepository
import com.englishunlocked.identity.application.RegistrationMailOutbox
import com.englishunlocked.identity.application.SessionIssuer
import com.englishunlocked.identity.application.TokenPair
import com.englishunlocked.identity.application.UserRepository
import com.englishunlocked.identity.application.VerificationCodeGenerator
import com.englishunlocked.identity.application.VerificationCodeHasher
import com.englishunlocked.identity.domain.CodeHash
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.Password
import com.englishunlocked.identity.domain.PasswordHash
import com.englishunlocked.identity.domain.PendingRegistration
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.RegistrationMail
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import com.englishunlocked.identity.domain.VerificationCode
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** Đồng hồ chỉnh được cho test service. */
class MutableClock(
    var now: Instant,
) : Clock() {
    override fun getZone() = ZoneOffset.UTC

    override fun withZone(zone: java.time.ZoneId?) = this

    override fun instant(): Instant = now

    fun advanceSeconds(seconds: Long) {
        now = now.plusSeconds(seconds)
    }
}

class FakeUsers : UserRepository {
    val byId = linkedMapOf<UserId, UserAccount>()

    /** Giả lập lỗi khi ghi tài khoản (T4). */
    var failOnSave: RuntimeException? = null
    var refuseCompleteUnverified = false

    override fun findById(id: UserId) = byId[id]

    override fun findByEmail(email: Email) = byId.values.firstOrNull { it.email == email }

    override fun existsByEmail(email: Email) = findByEmail(email) != null

    override fun save(user: UserAccount) {
        failOnSave?.let { throw it }
        byId[user.id] = user
    }

    @Suppress("ReturnCount") // fake cho test (chỉ thêm suppress, không đổi hành vi)
    override fun completeUnverified(user: UserAccount): Boolean {
        if (refuseCompleteUnverified) return false
        val current = byId[user.id] ?: return false
        if (current.emailVerified) return false
        byId[user.id] = user
        return true
    }
}

class FakeRegistrations : PendingRegistrationRepository {
    val byId = linkedMapOf<RegistrationId, PendingRegistration>()

    override fun save(registration: PendingRegistration) {
        byId[registration.id] = registration
    }

    override fun findById(id: RegistrationId) = byId[id]

    @Suppress("ReturnCount") // fake cho test (chỉ thêm suppress, không đổi hành vi)
    override fun recordFailedAttempt(id: RegistrationId): Int? {
        val r = byId[id] ?: return null
        if (r.failedAttempts >= PendingRegistration.MAX_ATTEMPTS) return null
        byId[id] = r.copy(failedAttempts = r.failedAttempts + 1)
        return r.failedAttempts + 1
    }

    override fun reissue(
        id: RegistrationId,
        codeHash: CodeHash,
        expiresAt: Instant,
    ) {
        val r = byId.getValue(id)
        byId[id] = r.copy(codeHash = codeHash, failedAttempts = 0, expiresAt = expiresAt)
    }

    @Suppress("ReturnCount") // fake cho test (chỉ thêm suppress, không đổi hành vi)
    override fun markConsumed(
        id: RegistrationId,
        now: Instant,
    ): Boolean {
        val r = byId[id] ?: return false
        if (r.consumedAt != null || r.invalidatedAt != null) return false
        byId[id] = r.copy(consumedAt = now)
        return true
    }

    override fun invalidateOthers(
        email: Email,
        except: RegistrationId,
        now: Instant,
    ): Int {
        val others =
            byId.values.filter {
                it.email == email &&
                    it.id != except &&
                    it.consumedAt == null &&
                    it.invalidatedAt == null
            }
        others.forEach { byId[it.id] = it.copy(invalidatedAt = now) }
        return others.size
    }

    override fun invalidateOpen(
        email: Email,
        now: Instant,
    ): Int {
        val open = byId.values.filter { it.email == email && it.consumedAt == null && it.invalidatedAt == null }
        open.forEach { byId[it.id] = it.copy(invalidatedAt = now) }
        return open.size
    }
}

class FakeSendLog : EmailSendLog {
    val entries = mutableListOf<Triple<Email, String, Instant>>()
    var locks = 0

    override fun lock(email: Email) {
        locks++
    }

    override fun sentSince(
        email: Email,
        since: Instant,
    ) = entries.filter { it.first == email && !it.third.isBefore(since) }.map { it.third }

    override fun record(
        email: Email,
        kind: String,
        at: Instant,
    ) {
        entries += Triple(email, kind, at)
    }
}

class FakeOutbox : RegistrationMailOutbox {
    val mails = mutableListOf<RegistrationMail>()

    val registrationIds = mutableListOf<RegistrationId>()

    override fun enqueue(
        registrationId: RegistrationId,
        mail: RegistrationMail,
    ) {
        registrationIds += registrationId
        mails += mail
    }
}

/** Hash giả có thể đọc được: "hash:<mật khẩu>". Đếm số lần so khớp để kiểm tra chống dò theo thời gian. */
class FakePasswordHasher : PasswordHasher {
    var hashCalls = 0
    var matchCalls = 0

    override fun hash(password: Password): PasswordHash {
        hashCalls++
        return PasswordHash("hash:${password.value}")
    }

    override fun matches(
        password: Password,
        hash: PasswordHash,
    ): Boolean {
        matchCalls++
        return hash.value == "hash:${password.value}"
    }
}

class FakeCodeHasher : VerificationCodeHasher {
    override fun hash(
        id: RegistrationId,
        code: VerificationCode,
    ) = CodeHash("${id.value}:${code.value}")

    override fun matches(
        id: RegistrationId,
        code: VerificationCode,
        hash: CodeHash,
    ) = hash.value == "${id.value}:${code.value}"
}

class SequenceCodes(
    vararg codes: Int,
) : VerificationCodeGenerator {
    private val queue = ArrayDeque(codes.toList())
    val issued = mutableListOf<VerificationCode>()

    override fun next(): VerificationCode =
        VerificationCode.fromNumberForTest(queue.removeFirst()).also { issued += it }
}

class FakeSessions : SessionIssuer {
    val issuedFor = mutableListOf<UserId>()

    override fun issue(
        userId: UserId,
        now: Instant,
    ): TokenPair {
        issuedFor += userId
        return TokenPair("access-${userId.value}", "refresh-${issuedFor.size}", 900)
    }
}

/** Dựng trạng thái trực tiếp bằng constructor để Red không phụ thuộc factory chưa hiện thực. */
@Suppress("LongParameterList") // fake cho test (chỉ thêm suppress, không đổi hành vi)
fun pending(
    email: Email,
    createdAt: Instant,
    password: String? = "mat khau 123",
    code: VerificationCode = VerificationCode.fromNumberForTest(111_111),
    id: RegistrationId = RegistrationId.new(),
    failedAttempts: Int = 0,
    decoy: Boolean = false,
    consumedAt: Instant? = null,
    invalidatedAt: Instant? = null,
) = PendingRegistration(
    id = id,
    email = email,
    displayName = "An",
    passwordHash = password?.let { PasswordHash("hash:$it") },
    codeHash = CodeHash("${id.value}:${code.value}"),
    failedAttempts = failedAttempts,
    expiresAt = createdAt.plus(PendingRegistration.CODE_TTL),
    createdAt = createdAt,
    consumedAt = consumedAt,
    invalidatedAt = invalidatedAt,
    decoy = decoy,
)

fun verifiedUser(
    email: Email,
    at: Instant,
    password: String? = "old pass",
) = UserAccount(
    UserId.new(),
    email,
    "An",
    at,
    emailVerified = true,
    passwordHash =
        password?.let {
            PasswordHash("hash:$it")
        },
)

fun VerificationCode.Companion.fromNumberForTest(n: Int): VerificationCode {
    val ctor = VerificationCode::class.java.getDeclaredConstructor(String::class.java)
    ctor.isAccessible = true
    return ctor.newInstance("%06d".format(n))
}
