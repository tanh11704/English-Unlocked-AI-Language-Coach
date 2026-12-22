package com.englishunlocked.platform.web

import com.englishunlocked.platform.error.BadRequestException
import com.englishunlocked.platform.error.ForbiddenException
import com.englishunlocked.platform.error.TooManyRequestsException
import com.englishunlocked.platform.error.UnauthorizedException
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Duration

class ProblemDetailsStatusTest {
    class Bad : BadRequestException("PROBE_BAD", "Yêu cầu chưa đúng.") {
        override val properties = mapOf<String, Any>("remainingAttempts" to 3)
    }

    class Unauthorized : UnauthorizedException("PROBE_UNAUTHORIZED", "Chưa đăng nhập.")

    class Forbidden : ForbiddenException("PROBE_FORBIDDEN", "Không được phép.")

    class TooMany : TooManyRequestsException("PROBE_TOO_MANY", "Thử lại sau.", Duration.ofMillis(41_200))

    @RestController
    class Probe {
        @GetMapping("/bad")
        fun bad(): String = throw Bad()

        @GetMapping("/unauthorized")
        fun unauthorized(): String = throw Unauthorized()

        @GetMapping("/forbidden")
        fun forbidden(): String = throw Forbidden()

        @GetMapping("/too-many")
        fun tooMany(): String = throw TooMany()
    }

    private val mvc =
        MockMvcBuilders.standaloneSetup(Probe()).setControllerAdvice(ProblemDetailsHandler()).build()

    @Test
    fun `should map bad request with safe extension properties`() {
        mvc.get("/bad").andExpect {
            status { isBadRequest() }
            jsonPath("$.errorCode") { value("PROBE_BAD") }
            jsonPath("$.remainingAttempts") { value(3) }
        }
    }

    @Test
    fun `should map unauthorized and forbidden`() {
        mvc.get("/unauthorized").andExpect {
            status { isUnauthorized() }
            jsonPath("$.errorCode") { value("PROBE_UNAUTHORIZED") }
        }
        mvc.get("/forbidden").andExpect {
            status { isForbidden() }
            jsonPath("$.errorCode") { value("PROBE_FORBIDDEN") }
        }
    }

    @Test
    fun `should map too many requests with Retry-After rounded up to whole seconds`() {
        mvc.get("/too-many").andExpect {
            status { isTooManyRequests() }
            header { string("Retry-After", "42") }
            jsonPath("$.errorCode") { value("PROBE_TOO_MANY") }
        }
    }
}
