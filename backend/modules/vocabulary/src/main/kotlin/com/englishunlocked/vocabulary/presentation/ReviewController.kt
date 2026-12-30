package com.englishunlocked.vocabulary.presentation

import com.englishunlocked.contract.api.ReviewApi
import com.englishunlocked.contract.model.DueReview
import com.englishunlocked.contract.model.ReviewInput
import com.englishunlocked.contract.model.ReviewIntervals
import com.englishunlocked.contract.model.ReviewResult
import com.englishunlocked.srs.api.ReviewCommand
import com.englishunlocked.srs.api.ReviewRating
import com.englishunlocked.vocabulary.application.ReviewService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.time.ZoneOffset

@RestController
class ReviewController(
    private val service: ReviewService,
) : ReviewApi {
    override fun listDueReviews(): ResponseEntity<List<DueReview>> =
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

    override fun submitReview(reviewInput: ReviewInput): ResponseEntity<ReviewResult> {
        val command =
            ReviewCommand(
                owner().value,
                reviewInput.cardId,
                reviewInput.clientReviewId,
                ReviewRating.valueOf(reviewInput.rating.value),
            )
        val saved = service.submit(command)
        return ResponseEntity.ok(
            ReviewResult(
                command.id,
                command.card,
                saved.reviewedAt.atOffset(ZoneOffset.UTC),
                saved.due.atOffset(ZoneOffset.UTC),
                ReviewResult.State.forValue(saved.state),
                saved.difficulty,
                saved.stability,
                saved.retrievabilityBefore,
            ),
        )
    }
}
