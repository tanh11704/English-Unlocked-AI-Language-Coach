package com.englishunlocked.vocabulary.presentation.dto

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Min
import java.time.OffsetDateTime
import java.util.UUID

@Schema(name = "DueReview")
data class DueReview(
    @param:JsonProperty("card")
    val card: Card,
    @param:JsonProperty("intervals")
    val intervals: ReviewIntervals,
)

@Schema(
    name = "ReviewIntervals",
    description =
        "Khoảng ôn dự kiến theo giây, dùng cùng mẫu fuzz khi lưu nếu " +
            "trạng thái thẻ và đầu vào FSRS không đổi.",
)
data class ReviewIntervals(
    @field:Min(1)
    @param:JsonProperty("again")
    val again: Long,
    @field:Min(1)
    @param:JsonProperty("hard")
    val hard: Long,
    @field:Min(1)
    @param:JsonProperty("good")
    val good: Long,
    @field:Min(1)
    @param:JsonProperty("easy")
    val easy: Long,
)

enum class ReviewRatingDto {
    AGAIN,
    HARD,
    GOOD,
    EASY,
}

@Schema(name = "ReviewInput")
data class ReviewInput(
    @param:JsonProperty("clientReviewId")
    val clientReviewId: UUID,
    @param:JsonProperty("cardId")
    val cardId: UUID,
    @field:Schema(description = "Tự đánh giá theo thứ tự FSRS 1 đến 4.")
    @param:JsonProperty("rating")
    val rating: ReviewRatingDto,
)

enum class ReviewStateDto {
    LEARNING,
    REVIEW,
    RELEARNING,
}

@Schema(name = "ReviewResult")
data class ReviewResult(
    @param:JsonProperty("clientReviewId")
    val clientReviewId: UUID,
    @param:JsonProperty("cardId")
    val cardId: UUID,
    @field:Schema(description = "Thời điểm server ghi nhận lượt ôn theo UTC.")
    @param:JsonProperty("reviewedAt")
    val reviewedAt: OffsetDateTime,
    @field:Schema(description = "Thời điểm ôn tiếp theo theo UTC.")
    @param:JsonProperty("due")
    val due: OffsetDateTime,
    @param:JsonProperty("state")
    val state: ReviewStateDto,
    @field:Schema(minimum = "1", maximum = "10")
    @param:JsonProperty("difficulty")
    val difficulty: Double,
    @field:Schema(minimum = "0", exclusiveMinimum = true, description = "Đơn vị ngày.")
    @param:JsonProperty("stability")
    val stability: Double,
    @field:Schema(
        minimum = "0",
        maximum = "1",
        description = "Xác suất nhớ tại reviewedAt trước khi cập nhật, bằng 0 với thẻ mới.",
    )
    @param:JsonProperty("retrievabilityBefore")
    val retrievabilityBefore: Double,
)

@Schema(
    name = "ReviewProblemDetail",
    description = "Lỗi RFC 9457. Thẻ không thuộc người học và thẻ không tồn tại cùng trả 404.",
)
data class ReviewProblemDetail(
    @param:JsonProperty("type")
    val type: String? = null,
    @param:JsonProperty("title")
    val title: String? = null,
    @param:JsonProperty("status")
    val status: Int,
    @param:JsonProperty("detail")
    val detail: String? = null,
    @param:JsonProperty("errorCode")
    val errorCode: ReviewErrorCode,
)

enum class ReviewErrorCode {
    INVALID_REQUEST,
    UNAUTHENTICATED,
    SRS_CARD_NOT_FOUND,
    SRS_REVIEW_CONFLICT,
    INTERNAL_ERROR,
}
