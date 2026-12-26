package com.englishunlocked.identity.presentation

import com.englishunlocked.contract.api.SessionApi
import com.englishunlocked.contract.model.RefreshRequest
import com.englishunlocked.contract.model.TokenResponse
import com.englishunlocked.identity.application.RefreshSessionUseCase
import com.englishunlocked.identity.domain.UnauthenticatedException
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController

@RestController
class SessionController(
    private val sessions: RefreshSessionUseCase,
) : SessionApi {
    override fun refreshSession(refreshRequest: RefreshRequest): ResponseEntity<TokenResponse> {
        val tokens = sessions.refresh(refreshRequest.refreshToken) ?: throw UnauthenticatedException()
        return ResponseEntity.ok(tokens.toResponse())
    }
}
