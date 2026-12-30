package com.englishunlocked.vocabulary.application

import com.englishunlocked.identity.api.IdentityQueries
import com.englishunlocked.platform.error.NotFoundException
import com.englishunlocked.platform.error.UnauthorizedException
import com.englishunlocked.vocabulary.domain.Deck
import com.englishunlocked.vocabulary.domain.DeckDetails
import com.englishunlocked.vocabulary.domain.DeckId
import com.englishunlocked.vocabulary.domain.OwnerId
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

interface DeckRepository {
    fun list(owner: OwnerId): List<Deck>

    fun lock(
        owner: OwnerId,
        id: DeckId,
    ): Boolean

    fun find(
        owner: OwnerId,
        id: DeckId,
    ): Deck?

    fun insert(
        owner: OwnerId,
        deck: Deck,
    )

    fun update(
        owner: OwnerId,
        deck: Deck,
    ): Boolean

    fun delete(
        owner: OwnerId,
        id: DeckId,
    ): Boolean
}

class InactiveOwner : UnauthorizedException("UNAUTHENTICATED", "Bạn cần đăng nhập để tiếp tục.")

class DeckNotFound : NotFoundException("VOCABULARY_NOT_FOUND", "Không tìm thấy bộ thẻ.")

@Service
@Transactional
class DeckService(
    private val accounts: IdentityQueries,
    private val decks: DeckRepository,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun list(owner: OwnerId): List<Deck> = decks.list(active(owner))

    @Transactional(readOnly = true)
    fun get(
        owner: OwnerId,
        id: DeckId,
    ): Deck = decks.find(active(owner), id) ?: throw DeckNotFound()

    fun lock(
        owner: OwnerId,
        id: DeckId,
    ) {
        if (!decks.lock(active(owner), id)) throw DeckNotFound()
    }

    fun create(
        owner: OwnerId,
        details: DeckDetails,
    ): Deck {
        val deck = Deck(DeckId.new(clock.instant()), details)
        decks.insert(active(owner), deck)
        return deck
    }

    fun update(
        owner: OwnerId,
        id: DeckId,
        details: DeckDetails,
    ): Deck {
        val deck = Deck(id, details)
        if (!decks.update(active(owner), deck)) throw DeckNotFound()
        return deck
    }

    fun delete(
        owner: OwnerId,
        id: DeckId,
    ) {
        if (!decks.delete(active(owner), id)) throw DeckNotFound()
    }

    internal fun active(owner: OwnerId): OwnerId {
        if (!accounts.isActive(owner.value)) throw InactiveOwner()
        return owner
    }
}
