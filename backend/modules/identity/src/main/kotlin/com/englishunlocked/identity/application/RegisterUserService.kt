package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.EmailAlreadyUsedException
import com.englishunlocked.identity.domain.UserAccount
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Service
class RegisterUserService(
    private val users: UserRepository,
    private val clock: Clock,
) : RegisterUserUseCase {
    @Transactional
    override fun register(command: RegisterUserCommand): UserAccount {
        val email = Email.of(command.email)
        if (users.existsByEmail(email)) {
            throw EmailAlreadyUsedException(email)
        }
        val user = UserAccount.register(email, command.displayName, clock.instant())
        users.save(user)
        return user
    }
}
