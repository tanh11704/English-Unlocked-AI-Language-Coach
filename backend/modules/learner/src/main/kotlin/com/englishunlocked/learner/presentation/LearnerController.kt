package com.englishunlocked.learner.presentation

import com.englishunlocked.learner.application.ProfileService
import com.englishunlocked.learner.domain.Profile
import com.englishunlocked.learner.presentation.dto.LearnerProfile
import com.englishunlocked.platform.web.ApiProblemDetail
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
@Tag(name = "Learner")
class LearnerController(
    private val service: ProfileService,
) {
    @GetMapping("/api/v1/me/learner-profile")
    @Operation(
        operationId = "getLearnerProfile",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Hồ sơ học tập của người dùng hiện tại",
            content = [
                Content(
                    mediaType = "application/json",
                    schema = Schema(implementation = LearnerProfile::class),
                ),
            ],
        ),
        ApiResponse(responseCode = "204", description = "Chưa thiết lập hồ sơ", content = [Content()]),
        ApiResponse(
            responseCode = "401",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "500",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
    )
    fun getLearnerProfile(): ResponseEntity<LearnerProfile> {
        val profile = service.find(currentLearner()) ?: return ResponseEntity.noContent().build()
        return ResponseEntity.ok(profile.toDto())
    }

    @PutMapping("/api/v1/me/learner-profile")
    @Operation(
        operationId = "putLearnerProfile",
        description = "Tạo hoặc thay thế hồ sơ của chủ JWT. Dữ liệu không hợp lệ trả 400 INVALID_REQUEST.",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Hồ sơ học tập của người dùng hiện tại",
            content = [
                Content(
                    mediaType = "application/json",
                    schema = Schema(implementation = LearnerProfile::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "400",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "401",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "500",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
    )
    fun putLearnerProfile(
        @Valid @RequestBody learnerProfile: LearnerProfile,
    ): ResponseEntity<LearnerProfile> {
        val profile =
            with(learnerProfile) {
                Profile(
                    goals,
                    dailyMinutes,
                    sourceLanguage,
                    targetLanguage,
                    locale,
                    profession,
                    techStack,
                    personalityId,
                    roastLevel,
                )
            }
        return ResponseEntity.ok(service.save(currentLearner(), profile).toDto())
    }

    private fun Profile.toDto() =
        LearnerProfile(
            goals,
            dailyMinutes,
            sourceLanguage,
            targetLanguage,
            locale,
            profession,
            techStack,
            personalityId,
            roastLevel,
        )
}
