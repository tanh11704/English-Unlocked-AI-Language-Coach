package com.englishunlocked.identity.application

import com.englishunlocked.identity.api.IdentityQueries
import com.englishunlocked.identity.domain.AccountStatus
import com.englishunlocked.identity.domain.UserId
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class IdentityQueriesService(
    private val users: UserRepository,
) : IdentityQueries {
    @Transactional(readOnly = true)
    override fun userExists(id: UUID): Boolean = users.findById(UserId(id)) != null

    @Transactional(readOnly = true)
    override fun isActive(id: UUID): Boolean = users.findById(UserId(id))?.status == AccountStatus.ACTIVE
}
