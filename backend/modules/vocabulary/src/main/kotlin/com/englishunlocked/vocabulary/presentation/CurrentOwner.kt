package com.englishunlocked.vocabulary.presentation

import com.englishunlocked.vocabulary.application.InactiveOwner
import com.englishunlocked.vocabulary.domain.OwnerId
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import java.util.UUID

internal fun owner(): OwnerId {
    val auth = SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken ?: throw InactiveOwner()
    return OwnerId(runCatching { UUID.fromString(auth.token.subject) }.getOrNull() ?: throw InactiveOwner())
}
