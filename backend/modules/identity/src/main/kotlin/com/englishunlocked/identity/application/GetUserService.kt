package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import com.englishunlocked.identity.domain.UserNotFoundException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class GetUserService(
    private val users: UserRepository,
) : GetUserUseCase {
    @Transactional(readOnly = true)
    override fun get(id: UserId): UserAccount = users.findById(id) ?: throw UserNotFoundException(id)
}
