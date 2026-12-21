package com.englishunlocked.identity.domain

import com.englishunlocked.platform.error.ConflictException
import com.englishunlocked.platform.error.NotFoundException

class EmailAlreadyUsedException(
    @Suppress("UnusedPrivateProperty") email: Email,
) : ConflictException("IDENTITY_EMAIL_ALREADY_USED", "Email đã được dùng.")

class UserNotFoundException(
    @Suppress("UnusedPrivateProperty") id: UserId,
) : NotFoundException("IDENTITY_USER_NOT_FOUND", "Không tìm thấy người dùng.")
