package com.englishunlocked.identity.domain

import com.englishunlocked.platform.error.ConflictException
import com.englishunlocked.platform.error.NotFoundException

class EmailAlreadyUsedException(
    email: Email,
) : ConflictException("IDENTITY_EMAIL_ALREADY_USED", "Email ${email.value} đã được dùng")

class UserNotFoundException(
    id: UserId,
) : NotFoundException("IDENTITY_USER_NOT_FOUND", "Không tìm thấy user ${id.value}")
