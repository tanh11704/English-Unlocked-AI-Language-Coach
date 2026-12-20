package com.englishunlocked.identity.presentation

import com.englishunlocked.contract.api.UsersApi
import com.englishunlocked.contract.model.RegisterUserRequest
import com.englishunlocked.contract.model.UserResponse
import com.englishunlocked.identity.application.GetUserUseCase
import com.englishunlocked.identity.application.RegisterUserCommand
import com.englishunlocked.identity.application.RegisterUserUseCase
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.time.ZoneOffset
import java.util.UUID

@RestController
class UserController(
    private val registerUser: RegisterUserUseCase,
    private val getUser: GetUserUseCase,
) : UsersApi {
    override fun registerUser(registerUserRequest: RegisterUserRequest): ResponseEntity<UserResponse> {
        val user =
            registerUser.register(
                RegisterUserCommand(registerUserRequest.email, registerUserRequest.displayName),
            )
        return ResponseEntity.status(HttpStatus.CREATED).body(user.toResponse())
    }

    override fun getUser(id: UUID): ResponseEntity<UserResponse> =
        ResponseEntity.ok(getUser.get(UserId(id)).toResponse())
}

private fun UserAccount.toResponse(): UserResponse =
    UserResponse(
        id = id.value,
        email = email.value,
        displayName = displayName,
        createdAt = createdAt.atOffset(ZoneOffset.UTC),
    )
