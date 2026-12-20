package com.englishunlocked.platform.web

import com.englishunlocked.platform.error.ConflictException
import com.englishunlocked.platform.error.DomainException
import com.englishunlocked.platform.error.NotFoundException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class ProblemDetailsHandler {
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
}
