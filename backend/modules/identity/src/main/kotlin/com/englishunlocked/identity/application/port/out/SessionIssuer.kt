package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.UserId
import java.time.Instant

data class TokenPair(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSeconds: Long,
) {
    override fun toString(): String = "TokenPair(***)"
}

fun interface SessionIssuer {
    fun issue(
        userId: UserId,
        now: Instant,
    ): TokenPair
}
