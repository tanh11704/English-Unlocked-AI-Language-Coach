package com.englishunlocked.vocabulary.presentation

import com.englishunlocked.srs.api.ReviewCommand
import com.englishunlocked.srs.api.ReviewRating
import com.englishunlocked.vocabulary.application.ReviewService
import com.englishunlocked.vocabulary.presentation.dto.DueReview
import com.englishunlocked.vocabulary.presentation.dto.ReviewInput
import com.englishunlocked.vocabulary.presentation.dto.ReviewIntervals
import com.englishunlocked.vocabulary.presentation.dto.ReviewProblemDetail
import com.englishunlocked.vocabulary.presentation.dto.ReviewResult
import com.englishunlocked.vocabulary.presentation.dto.ReviewStateDto
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.ArraySchema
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
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.time.ZoneOffset

@RestController
@Tag(name = "Review")
class ReviewController(
    private val service: ReviewService,
) {
    @GetMapping("/api/v1/reviews/due")
    @Operation(
        operationId = "listDueReviews",
        description = "Thẻ đến hạn của người học hiện tại. Xem trước không ghi lượt ôn hay thay đổi lịch.",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Danh sách rỗng nếu không có thẻ đến hạn.",
            content = [
                Content(
                    mediaType = "application/json",
                    array = ArraySchema(schema = Schema(implementation = DueReview::class)),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "401",
            description = "Lỗi RFC 9457. Thẻ không thuộc người học và thẻ không tồn tại cùng trả 404.",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ReviewProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "500",
            description = "Lỗi RFC 9457. Thẻ không thuộc người học và thẻ không tồn tại cùng trả 404.",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ReviewProblemDetail::class),
                ),
            ],
        ),
    )
    fun listDueReviews(): ResponseEntity<List<DueReview>> =
        ResponseEntity.ok(
            service.due(owner()).map { (card, preview) ->
                val intervals =
                    with(preview.intervals) {
                        ReviewIntervals(
                            getValue(ReviewRating.AGAIN),
                            getValue(ReviewRating.HARD),
                            getValue(ReviewRating.GOOD),
                            getValue(ReviewRating.EASY),
                        )
                    }
                DueReview(card.response(), intervals)
            },
        )

    @PostMapping("/api/v1/reviews")
    @Operation(
        operationId = "submitReview",
        description =
            "Ghi một lượt ôn online theo giờ server. Gửi lại cùng clientReviewId với cùng thẻ, " +
                "rating và chủ sở hữu trả lại kết quả đã lưu, không tính lượt mới.",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Trạng thái sau lượt ôn.",
            content = [Content(mediaType = "application/json", schema = Schema(implementation = ReviewResult::class))],
        ),
        ApiResponse(
            responseCode = "400",
            description = "Lỗi RFC 9457. Thẻ không thuộc người học và thẻ không tồn tại cùng trả 404.",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ReviewProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "401",
            description = "Lỗi RFC 9457. Thẻ không thuộc người học và thẻ không tồn tại cùng trả 404.",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ReviewProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "404",
            description = "Lỗi RFC 9457. Thẻ không thuộc người học và thẻ không tồn tại cùng trả 404.",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ReviewProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "409",
            description = "Lỗi RFC 9457. Thẻ không thuộc người học và thẻ không tồn tại cùng trả 404.",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ReviewProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "500",
            description = "Lỗi RFC 9457. Thẻ không thuộc người học và thẻ không tồn tại cùng trả 404.",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ReviewProblemDetail::class),
                ),
            ],
        ),
    )
    fun submitReview(
        @Valid @RequestBody reviewInput: ReviewInput,
    ): ResponseEntity<ReviewResult> {
        val command =
            ReviewCommand(
                owner().value,
                reviewInput.cardId,
                reviewInput.clientReviewId,
                ReviewRating.valueOf(reviewInput.rating.name),
            )
        val saved = service.submit(command)
        return ResponseEntity.ok(
            ReviewResult(
                command.id,
                command.card,
                saved.reviewedAt.atOffset(ZoneOffset.UTC),
                saved.due.atOffset(ZoneOffset.UTC),
                ReviewStateDto.valueOf(saved.state),
                saved.difficulty,
                saved.stability,
                saved.retrievabilityBefore,
            ),
        )
    }
}
