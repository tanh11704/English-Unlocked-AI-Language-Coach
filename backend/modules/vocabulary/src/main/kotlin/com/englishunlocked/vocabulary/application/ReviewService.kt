package com.englishunlocked.vocabulary.application

import com.englishunlocked.platform.error.NotFoundException
import com.englishunlocked.srs.api.Preview
import com.englishunlocked.srs.api.Receipt
import com.englishunlocked.srs.api.ReviewCommand
import com.englishunlocked.srs.api.ReviewScheduler
import com.englishunlocked.vocabulary.domain.Card
import com.englishunlocked.vocabulary.domain.OwnerId
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

interface ReviewCards {
    fun visible(
        owner: OwnerId,
        ids: List<UUID>,
    ): List<Card>

    fun lockVisible(
        owner: OwnerId,
        id: UUID,
    ): Boolean
}

class UnavailableCard : NotFoundException("SRS_CARD_NOT_FOUND", "Không tìm thấy thẻ.")

@Service
class ReviewService(
    private val decks: DeckService,
    private val cards: ReviewCards,
    private val scheduler: ReviewScheduler,
) {
    @Transactional(readOnly = true)
    fun due(owner: OwnerId): List<Pair<Card, Preview>> {
        val previews = scheduler.due(decks.active(owner).value)
        if (previews.isEmpty()) return emptyList()
        val content = cards.visible(owner, previews.map { it.card }).associateBy { it.id.value }
        return previews.mapNotNull { preview -> content[preview.card]?.let { it to preview } }
    }

    @Transactional
    fun submit(command: ReviewCommand): Receipt {
        val owner = decks.active(OwnerId(command.owner))
        if (!cards.lockVisible(owner, command.card)) throw UnavailableCard()
        return scheduler.submit(command)
    }
}
