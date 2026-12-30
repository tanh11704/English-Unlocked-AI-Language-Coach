package com.englishunlocked.learner.presentation

import com.englishunlocked.learner.application.ReviewSettingsService
import com.englishunlocked.learner.domain.DesiredRetention
import com.englishunlocked.learner.presentation.dto.ReviewSettings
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
@Tag(name = "ReviewSettings")
class ReviewSettingsController(
    private val service: ReviewSettingsService,
) {
    @GetMapping("/api/v1/me/review-settings")
    @Operation(
        operationId = "getReviewSettings",
        description = "Trả mục tiêu ghi nhớ của chủ JWT, mặc định 0.90 kể cả khi chưa thiết lập hồ sơ.",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Thiết lập ôn tập hiện tại",
            content = [
                Content(
                    mediaType = "application/json",
                    schema = Schema(implementation = ReviewSettings::class),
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
    fun getReviewSettings(): ResponseEntity<ReviewSettings> =
        ResponseEntity.ok(ReviewSettings(service.get(currentLearner()).ratio))

    @PutMapping("/api/v1/me/review-settings")
    @Operation(
        operationId = "putReviewSettings",
        description =
            "Lưu mục tiêu ghi nhớ của chủ JWT cho các lần xem trước và ôn tiếp theo. " +
                "Không thay đổi lịch đã lưu hay mục tiêu học. Giá trị không hợp lệ trả 400 INVALID_REQUEST.",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Thiết lập ôn tập đã lưu",
            content = [
                Content(
                    mediaType = "application/json",
                    schema = Schema(implementation = ReviewSettings::class),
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
    fun putReviewSettings(
        @Valid @RequestBody reviewSettings: ReviewSettings,
    ): ResponseEntity<ReviewSettings> {
        val target = DesiredRetention.ofRatio(reviewSettings.desiredRetention)
        val saved = service.save(currentLearner(), target)
        return ResponseEntity.ok(ReviewSettings(saved.ratio))
    }
}
