package com.englishunlocked.identity.infrastructure.security

import com.englishunlocked.identity.domain.UserId
import com.englishunlocked.identity.domain.UserNotFoundException
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpMethod
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.authorization.AuthorizationDecision
import org.springframework.security.authorization.AuthorizationManager
import org.springframework.security.core.Authentication
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.security.web.access.AccessDeniedHandler
import org.springframework.security.web.access.intercept.RequestAuthorizationContext
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.servlet.HandlerExceptionResolver
import org.springframework.web.servlet.resource.NoResourceFoundException
import java.util.UUID
import java.util.function.Supplier

/**
 * /api/v1/users cũ (deprecated, gỡ trước deploy đầu tiên).
 * GET /users/{id}: chỉ chủ tài khoản (sub của JWT) đọc được; id khác trả 404 giống hệt id không tồn tại.
 * POST /users: chỉ có ở profile local/test; profile khác trả 404 như đường dẫn không tồn tại.
 */
internal object LegacyUsersAccess {
    const val USERS_PATH = "/api/v1/users"
    const val USER_PATH = "/api/v1/users/{id}"
    private const val ID_VARIABLE = "id"
    private const val USER_PATH_PREFIX = "/api/v1/users/"

    /** Đúng chủ tài khoản thì cho qua. Ẩn danh bị từ chối → 401; người khác bị từ chối → [notFoundHandler]. */
    val ownerOnly =
        AuthorizationManager<RequestAuthorizationContext> { authentication: Supplier<out Authentication?>, context ->
            val subject = (authentication.get() as? JwtAuthenticationToken)?.token?.subject?.let(::uuidOrNull)
            val requested = context.variables[ID_VARIABLE]?.let(::uuidOrNull)
            // So theo giá trị UUID, không theo chuỗi (chữ hoa/thường)
            AuthorizationDecision(subject != null && subject == requested)
        }

    private fun uuidOrNull(value: String): UUID? = runCatching { UUID.fromString(value) }.getOrNull()

    /** Từ chối GET /users/{id} của người khác được trả như UserNotFoundException qua ProblemDetailsHandler. */
    fun notFoundHandler(resolver: HandlerExceptionResolver) =
        AccessDeniedHandler {
            request: HttpServletRequest,
            response: HttpServletResponse,
            denied: AccessDeniedException,
            ->
            val id = request.requestURI.removePrefix(USER_PATH_PREFIX)
            val userId = runCatching { UserId(UUID.fromString(id)) }.getOrNull()
            if (request.method == HttpMethod.GET.name() &&
                request.requestURI.startsWith(USER_PATH_PREFIX) &&
                userId != null
            ) {
                resolver.resolveException(request, response, null, UserNotFoundException(userId))
            } else {
                throw denied
            }
        }

    /** Chặn POST /users ngoài local/test bằng đúng phản hồi 404 của đường dẫn không tồn tại. */
    class CreationGuard(
        private val enabled: Boolean,
        private val resolver: HandlerExceptionResolver,
    ) : OncePerRequestFilter() {
        override fun shouldNotFilter(request: HttpServletRequest): Boolean =
            enabled || request.method != HttpMethod.POST.name() || request.requestURI != USERS_PATH

        override fun doFilterInternal(
            request: HttpServletRequest,
            response: HttpServletResponse,
            filterChain: FilterChain,
        ) {
            resolver.resolveException(
                request,
                response,
                null,
                NoResourceFoundException(HttpMethod.POST, request.requestURI, request.requestURI),
            )
        }
    }
}
