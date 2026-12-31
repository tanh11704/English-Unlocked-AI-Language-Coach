package com.englishunlocked.learner.presentation

import com.englishunlocked.learner.application.InterestService
import com.englishunlocked.learner.domain.Interests
import com.englishunlocked.learner.presentation.dto.LearnerInterests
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
class InterestController(
    private val service: InterestService,
) {
    @GetMapping("/api/v1/me/interests")
    @Operation(
        operationId = "getLearnerInterests",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Chủ đề quan tâm của người dùng hiện tại",
            content = [
                Content(
                    mediaType = "application/json",
                    schema = Schema(implementation = LearnerInterests::class),
                ),
            ],
        ),
        ApiResponse(responseCode = "204", description = "Chưa thiết lập chủ đề", content = [Content()]),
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
    fun getLearnerInterests(): ResponseEntity<LearnerInterests> {
        val topics = service.find(currentLearner()) ?: return ResponseEntity.noContent().build()
        return ResponseEntity.ok(LearnerInterests(topics.tags, topics.customText))
    }

    @PutMapping("/api/v1/me/interests")
    @Operation(
        operationId = "putLearnerInterests",
        description = "Tạo hoặc thay thế chủ đề của chủ JWT. Dữ liệu không hợp lệ trả 400 INVALID_REQUEST.",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Chủ đề quan tâm của người dùng hiện tại",
            content = [
                Content(
                    mediaType = "application/json",
                    schema = Schema(implementation = LearnerInterests::class),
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
    fun putLearnerInterests(
        @Valid @RequestBody body: LearnerInterests,
    ): ResponseEntity<LearnerInterests> {
        val topics = Interests(body.tags, body.customText)
        service.save(currentLearner(), topics)
        return ResponseEntity.ok(LearnerInterests(topics.tags, topics.customText))
    }
}
