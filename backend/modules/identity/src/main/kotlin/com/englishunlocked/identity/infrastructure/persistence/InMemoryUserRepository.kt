package com.englishunlocked.identity.infrastructure.persistence

import com.englishunlocked.identity.application.UserRepository
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import org.springframework.stereotype.Repository
import java.util.concurrent.ConcurrentHashMap

// Tạm thời; thay bằng JooqUserRepository ở EUALC-15
@Repository
class InMemoryUserRepository : UserRepository {
    private val store = ConcurrentHashMap<UserId, UserAccount>()

    override fun findById(id: UserId): UserAccount? = store[id]

    override fun existsByEmail(email: Email): Boolean = store.values.any { it.email == email }

    override fun save(user: UserAccount) {
        store[user.id] = user
    }
}
