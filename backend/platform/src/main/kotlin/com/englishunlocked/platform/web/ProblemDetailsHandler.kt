package com.englishunlocked.platform.web

import com.englishunlocked.platform.error.ConflictException
import com.englishunlocked.platform.error.DomainException
import com.englishunlocked.platform.error.NotFoundException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler

@RestControllerAdvice
class ProblemDetailsHandler : ResponseEntityExceptionHandler() {
    @ExceptionHandler(DomainException::class)
    fun handle(e: DomainException): ProblemDetail {
        val status =
            when (e) {
                is NotFoundException -> HttpStatus.NOT_FOUND
                is ConflictException -> HttpStatus.CONFLICT
                else -> HttpStatus.UNPROCESSABLE_CONTENT
            }
        return ProblemDetail.forStatusAndDetail(status, e.message ?: e.errorCode).apply {
            setProperty("errorCode", e.errorCode)
        }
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
}
