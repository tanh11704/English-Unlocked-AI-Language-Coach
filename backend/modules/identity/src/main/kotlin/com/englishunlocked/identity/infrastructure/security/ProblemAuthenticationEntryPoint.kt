package com.englishunlocked.identity.infrastructure.security

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.core.AuthenticationException
import org.springframework.security.web.AuthenticationEntryPoint

/** 401 theo RFC 9457 với errorCode UNAUTHENTICATED; không lộ lý do token sai. */
class ProblemAuthenticationEntryPoint : AuthenticationEntryPoint {
    override fun commence(
        request: HttpServletRequest,
        response: HttpServletResponse,
        authException: AuthenticationException,
    ) {
        response.status = HttpStatus.UNAUTHORIZED.value()
        response.contentType = MediaType.APPLICATION_PROBLEM_JSON_VALUE
        response.characterEncoding = Charsets.UTF_8.name()
        response.setHeader("WWW-Authenticate", "Bearer")
        response.writer.write(BODY)
    }

    private companion object {
        const val BODY =
            """{"type":"about:blank","title":"Unauthorized","status":401,""" +
                """"detail":"Bạn cần đăng nhập để tiếp tục.","errorCode":"UNAUTHENTICATED"}"""
    }
}
