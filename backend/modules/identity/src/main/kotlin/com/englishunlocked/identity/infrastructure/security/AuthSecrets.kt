package com.englishunlocked.identity.infrastructure.security

/**
 * Kiểm tra bí mật khi khởi động: tối thiểu 256 bit, hai khóa khác nhau,
 * ngoài profile local/test không được thiếu hoặc dùng giá trị dev/test.
 */
object AuthSecrets {
    const val MIN_BYTES = 32
    const val DEV_JWT_SECRET = "local-dev-only-jwt-secret-change-me-0123456789"
    const val DEV_CODE_KEY = "local-dev-only-code-hmac-key-change-me-0123456"
    const val TEST_JWT_SECRET = "test-jwt-secret-0123456789abcdef0123456789abcdef"
    const val TEST_CODE_KEY = "test-code-hmac-key-0123456789abcdef0123456789ab"
    const val JWT_PROPERTY = "app.auth.jwt-secret"
    const val CODE_PROPERTY = "app.auth.code-hmac-key"

    private val RELAXED_PROFILES = setOf("local", "test")
    private val NON_PRODUCTION_VALUES = setOf(DEV_JWT_SECRET, DEV_CODE_KEY, TEST_JWT_SECRET, TEST_CODE_KEY)

    /**
     * Quy tắc duy nhất cho mọi chỗ nới lỏng (secret dev/test, POST /users cũ): có ít nhất một profile
     * và mọi profile đang bật thuộc {local, test}. Không có profile hoặc có profile khác (prod, dev, staging…) → không.
     */
    fun isLocalOrTestOnly(activeProfiles: Collection<String>): Boolean =
        activeProfiles.isNotEmpty() && activeProfiles.all { it in RELAXED_PROFILES }

    fun validate(
        activeProfiles: Set<String>,
        jwtSecret: String?,
        codeHmacKey: String?,
    ) {
        val problems = problems(activeProfiles, jwtSecret, codeHmacKey)
        check(problems.isEmpty()) { problems.joinToString("; ") }
    }

    /** Danh sách vấn đề, không bao giờ chứa giá trị bí mật. */
    fun problems(
        activeProfiles: Set<String>,
        jwtSecret: String?,
        codeHmacKey: String?,
    ): List<String> {
        val relaxed = isLocalOrTestOnly(activeProfiles)
        val problems = mutableListOf<String>()
        for ((name, value) in listOf(JWT_PROPERTY to jwtSecret, CODE_PROPERTY to codeHmacKey)) {
            when {
                value.isNullOrEmpty() -> problems += "$name chưa được cấu hình"
                value.toByteArray(Charsets.UTF_8).size < MIN_BYTES -> problems += "$name cần tối thiểu 256 bit"
                !relaxed && value in NON_PRODUCTION_VALUES ->
                    problems += "$name đang dùng giá trị chỉ dành cho local/test"
            }
        }
        if (!jwtSecret.isNullOrEmpty() && jwtSecret == codeHmacKey) {
            problems += "$JWT_PROPERTY và $CODE_PROPERTY phải khác nhau"
        }
        return problems
    }
}
