package com.englishunlocked.vocabulary.presentation

import com.englishunlocked.platform.error.InvalidRequestException
import com.englishunlocked.vocabulary.application.CardService
import com.englishunlocked.vocabulary.domain.CardContent
import com.englishunlocked.vocabulary.domain.CardId
import com.englishunlocked.vocabulary.domain.CardType
import com.englishunlocked.vocabulary.domain.DeckId
import com.englishunlocked.vocabulary.domain.ItemKind
import com.englishunlocked.vocabulary.domain.OwnedDeck
import com.englishunlocked.vocabulary.domain.StudyNotes
import com.englishunlocked.vocabulary.presentation.dto.Card
import com.englishunlocked.vocabulary.presentation.dto.CardInput
import com.englishunlocked.vocabulary.presentation.dto.CardKindDto
import com.englishunlocked.vocabulary.presentation.dto.CardTypeDto
import com.englishunlocked.vocabulary.presentation.dto.VocabularyProblemDetail
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID
import com.englishunlocked.vocabulary.domain.Card as DomainCard

@RestController
@Tag(name = "Card")
class CardController(
    private val service: CardService,
) {
    @GetMapping("/api/v1/decks/{deckId}/cards")
    @Operation(
        operationId = "listCards",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Danh sách thẻ",
            content = [
                Content(
                    mediaType = "application/json",
                    array = ArraySchema(schema = Schema(implementation = Card::class)),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "400",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "401",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "404",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "500",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
    )
    fun listCards(
        @PathVariable deckId: UUID,
    ): ResponseEntity<List<Card>> = ResponseEntity.ok(service.list(deck(deckId)).map { it.response() })

    @GetMapping("/api/v1/decks/{deckId}/cards/{cardId}")
    @Operation(
        operationId = "getCard",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Chi tiết thẻ",
            content = [Content(mediaType = "application/json", schema = Schema(implementation = Card::class))],
        ),
        ApiResponse(
            responseCode = "400",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "401",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "404",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "500",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
    )
    fun getCard(
        @PathVariable deckId: UUID,
        @PathVariable cardId: UUID,
    ): ResponseEntity<Card> = ResponseEntity.ok(service.get(deck(deckId), CardId(cardId)).response())

    @PostMapping("/api/v1/decks/{deckId}/cards")
    @Operation(
        operationId = "createCard",
        description =
            "Tạo một mục từ và các thẻ đã chọn trong cùng transaction. Khi bỏ qua cardTypes, " +
                "chỉ tạo MEANING. CLOZE cần example có ngữ cảnh. LISTENING có thể tạo khi chưa có audio. " +
                "Trả thẻ đầu tiên theo thứ tự yêu cầu. Dùng listCards và itemId để xem các thẻ cùng mục từ.",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "201",
            description = "Đã tạo thẻ",
            content = [Content(mediaType = "application/json", schema = Schema(implementation = Card::class))],
        ),
        ApiResponse(
            responseCode = "400",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "401",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "404",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "409",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "500",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
    )
    fun createCard(
        @PathVariable deckId: UUID,
        @Valid @RequestBody cardInput: CardInput,
    ): ResponseEntity<Card> {
        val types = cardInput.cardTypes?.map { CardType.valueOf(it.name) }
        val created = service.create(deck(deckId), cardInput.content(), types)
        return ResponseEntity.status(HttpStatus.CREATED).body(created.response())
    }

    @PutMapping("/api/v1/decks/{deckId}/cards/{cardId}")
    @Operation(
        operationId = "updateCard",
        description =
            "Cập nhật nội dung, giữ nguyên id, itemId, loại thẻ và tiến độ của từng thẻ. " +
                "Không truyền cardTypes khi cập nhật.",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Đã cập nhật thẻ",
            content = [Content(mediaType = "application/json", schema = Schema(implementation = Card::class))],
        ),
        ApiResponse(
            responseCode = "400",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "401",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "404",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "409",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "500",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
    )
    fun updateCard(
        @PathVariable deckId: UUID,
        @PathVariable cardId: UUID,
        @Valid @RequestBody cardInput: CardInput,
    ): ResponseEntity<Card> {
        if (cardInput.cardTypes != null) throw InvalidRequestException()
        return ResponseEntity.ok(service.update(deck(deckId), CardId(cardId), cardInput.content()).response())
    }

    @DeleteMapping("/api/v1/decks/{deckId}/cards/{cardId}")
    @Operation(
        operationId = "deleteCard",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(responseCode = "204", description = "Đã xóa thẻ", content = [Content()]),
        ApiResponse(
            responseCode = "400",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "401",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "404",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "500",
            description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = VocabularyProblemDetail::class),
                ),
            ],
        ),
    )
    fun deleteCard(
        @PathVariable deckId: UUID,
        @PathVariable cardId: UUID,
    ): ResponseEntity<Void> {
        service.delete(deck(deckId), CardId(cardId))
        return ResponseEntity.noContent().build()
    }

    private fun deck(id: UUID) = OwnedDeck(owner(), DeckId(id))

    private fun CardInput.content() =
        CardContent(
            front,
            back,
            lemma,
            ItemKind.valueOf(kind.name),
            StudyNotes(
                ipa,
                meaningVi,
                definitionEn,
                example,
                collocations.orEmpty().toList(),
                commonMistake,
                memoryHook,
            ),
        )
}

internal fun DomainCard.response(): Card =
    with(content.notes) {
        Card(
            id.value,
            itemId.value,
            CardTypeDto.valueOf(type.name),
            content.front,
            content.back,
            content.lemma,
            CardKindDto.valueOf(content.kind.name),
            ipa,
            meaningVi,
            definitionEn,
            example,
            collocations,
            commonMistake,
            memoryHook,
        )
    }
