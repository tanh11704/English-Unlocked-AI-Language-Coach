package com.englishunlocked.learner.presentation

import com.englishunlocked.learner.application.InactiveLearner
import com.englishunlocked.learner.domain.LearnerId
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import java.util.UUID

internal fun currentLearner(): LearnerId {
    val auth =
        SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken ?: throw InactiveLearner()
    return LearnerId(runCatching { UUID.fromString(auth.token.subject) }.getOrNull() ?: throw InactiveLearner())
}
