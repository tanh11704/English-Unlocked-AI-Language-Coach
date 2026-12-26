package com.englishunlocked.identity.presentation

import com.englishunlocked.contract.api.MeApi
import com.englishunlocked.contract.model.UserResponse
import com.englishunlocked.identity.application.GetUserUseCase
import com.englishunlocked.identity.domain.AccountStatus
import com.englishunlocked.identity.domain.UnauthenticatedException
import com.englishunlocked.identity.domain.UserId
import com.englishunlocked.platform.error.NotFoundException
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.RestController
import java.time.ZoneOffset
import java.util.UUID

@RestController
class MeController(
    private val getUser: GetUserUseCase,
) : MeApi {
    override fun getMe(): ResponseEntity<UserResponse> {
        val user =
            try {
                getUser.get(currentUserId())
            } catch (_: NotFoundException) {
                throw UnauthenticatedException()
            }.takeIf { it.status == AccountStatus.ACTIVE } ?: throw UnauthenticatedException()
        return ResponseEntity.ok(
            UserResponse(
                id = user.id.value,
                email = user.email.value,
                displayName = user.displayName,
                createdAt = user.createdAt.atOffset(ZoneOffset.UTC),
            ),
        )
    }
}

internal fun currentUserId(): UserId {
    val subject =
        (SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken)
            ?.token
            ?.subject ?: throw UnauthenticatedException()
    return UserId(runCatching { UUID.fromString(subject) }.getOrNull() ?: throw UnauthenticatedException())
}
