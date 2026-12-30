package com.englishunlocked.vocabulary.presentation

import com.englishunlocked.vocabulary.application.DeckService
import com.englishunlocked.vocabulary.domain.DeckDetails
import com.englishunlocked.vocabulary.domain.DeckId
import com.englishunlocked.vocabulary.presentation.dto.Deck
import com.englishunlocked.vocabulary.presentation.dto.DeckInput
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
import com.englishunlocked.vocabulary.domain.Deck as DomainDeck

@RestController
@Tag(name = "Deck")
class DeckController(
    private val service: DeckService,
) {
    @GetMapping("/api/v1/decks")
    @Operation(
        operationId = "listDecks",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Danh sách bộ thẻ",
            content = [
                Content(
                    mediaType = "application/json",
                    array = ArraySchema(schema = Schema(implementation = Deck::class)),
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
    fun listDecks(): ResponseEntity<List<Deck>> = ResponseEntity.ok(service.list(owner()).map { it.response() })

    @PostMapping("/api/v1/decks")
    @Operation(
        operationId = "createDeck",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "201",
            description = "Đã tạo bộ thẻ",
            content = [Content(mediaType = "application/json", schema = Schema(implementation = Deck::class))],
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
    fun createDeck(
        @Valid @RequestBody deckInput: DeckInput,
    ): ResponseEntity<Deck> =
        ResponseEntity.status(HttpStatus.CREATED).body(service.create(owner(), deckInput.details()).response())

    @GetMapping("/api/v1/decks/{deckId}")
    @Operation(
        operationId = "getDeck",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Chi tiết bộ thẻ",
            content = [Content(mediaType = "application/json", schema = Schema(implementation = Deck::class))],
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
    fun getDeck(
        @PathVariable deckId: UUID,
    ): ResponseEntity<Deck> = ResponseEntity.ok(service.get(owner(), DeckId(deckId)).response())

    @PutMapping("/api/v1/decks/{deckId}")
    @Operation(
        operationId = "updateDeck",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Đã cập nhật bộ thẻ",
            content = [Content(mediaType = "application/json", schema = Schema(implementation = Deck::class))],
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
    fun updateDeck(
        @PathVariable deckId: UUID,
        @Valid @RequestBody deckInput: DeckInput,
    ): ResponseEntity<Deck> = ResponseEntity.ok(service.update(owner(), DeckId(deckId), deckInput.details()).response())

    @DeleteMapping("/api/v1/decks/{deckId}")
    @Operation(
        operationId = "deleteDeck",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(responseCode = "204", description = "Đã xóa bộ thẻ", content = [Content()]),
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
    fun deleteDeck(
        @PathVariable deckId: UUID,
    ): ResponseEntity<Void> {
        service.delete(owner(), DeckId(deckId))
        return ResponseEntity.noContent().build()
    }

    private fun DeckInput.details() = DeckDetails(name, description)

    private fun DomainDeck.response() = Deck(id.value, details.name, details.description)
}
