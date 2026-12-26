package com.englishunlocked.identity.presentation

import com.englishunlocked.contract.api.LogoutApi
import com.englishunlocked.contract.model.RefreshRequest
import com.englishunlocked.identity.application.LogoutUseCase
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController

@RestController
class LogoutController(
    private val sessions: LogoutUseCase,
) : LogoutApi {
    override fun logout(refreshRequest: RefreshRequest): ResponseEntity<Unit> {
        sessions.logout(refreshRequest.refreshToken)
        return ResponseEntity.noContent().build()
    }

    override fun logoutAll(): ResponseEntity<Unit> {
        sessions.logoutAll(currentUserId())
        return ResponseEntity.noContent().build()
    }
}
