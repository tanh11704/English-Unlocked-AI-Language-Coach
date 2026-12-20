package com.englishunlocked.platform.error

abstract class DomainException(
    val errorCode: String,
    message: String,
) : RuntimeException(message)

abstract class NotFoundException(
    errorCode: String,
    message: String,
) : DomainException(errorCode, message)

abstract class ConflictException(
    errorCode: String,
    message: String,
) : DomainException(errorCode, message)
