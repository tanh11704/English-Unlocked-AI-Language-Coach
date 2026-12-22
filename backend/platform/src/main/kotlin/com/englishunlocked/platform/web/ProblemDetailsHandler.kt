package com.englishunlocked.platform.web

import com.englishunlocked.platform.error.BadRequestException
import com.englishunlocked.platform.error.ConflictException
import com.englishunlocked.platform.error.DomainException
import com.englishunlocked.platform.error.ForbiddenException
import com.englishunlocked.platform.error.NotFoundException
import com.englishunlocked.platform.error.TooManyRequestsException
import com.englishunlocked.platform.error.UnauthorizedException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler

@RestControllerAdvice
class ProblemDetailsHandler : ResponseEntityExceptionHandler() {
    @ExceptionHandler(DomainException::class)
    fun handle(e: DomainException): ResponseEntity<ProblemDetail> {
        val status =
            when (e) {
                is BadRequestException -> HttpStatus.BAD_REQUEST
                is UnauthorizedException -> HttpStatus.UNAUTHORIZED
                is ForbiddenException -> HttpStatus.FORBIDDEN
                is NotFoundException -> HttpStatus.NOT_FOUND
                is ConflictException -> HttpStatus.CONFLICT
                is TooManyRequestsException -> HttpStatus.TOO_MANY_REQUESTS
                else -> HttpStatus.UNPROCESSABLE_CONTENT
            }
        val body =
            ProblemDetail.forStatusAndDetail(status, e.message ?: e.errorCode).apply {
                setProperty("errorCode", e.errorCode)
                e.properties.forEach { (name, value) -> setProperty(name, value) }
            }
        val response = ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON)
        if (e is TooManyRequestsException) {
            response.header(HttpHeaders.RETRY_AFTER, retryAfterSeconds(e).toString())
        }
        return response.body(body)
    }

    private fun retryAfterSeconds(e: TooManyRequestsException): Long {
        val millis = e.retryAfter.toMillis().coerceAtLeast(0)
        return (millis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND
    }

    @ExceptionHandler(Exception::class)
    fun unexpectedFailure(): ProblemDetail = safeProblem(HttpStatus.INTERNAL_SERVER_ERROR)

    override fun handleExceptionInternal(
        ex: Exception,
        body: Any?,
        headers: HttpHeaders,
        statusCode: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? = super.handleExceptionInternal(ex, safeProblem(statusCode), headers, statusCode, request)

    private fun safeProblem(status: HttpStatusCode): ProblemDetail {
        val clientError = status.is4xxClientError
        val detail = if (clientError) "Yêu cầu không hợp lệ." else "Đã xảy ra lỗi hệ thống."
        return ProblemDetail.forStatusAndDetail(status, detail).apply {
            setProperty("errorCode", if (clientError) "INVALID_REQUEST" else "INTERNAL_ERROR")
        }
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
    }
}
