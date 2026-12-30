package com.englishunlocked.vocabulary.presentation.dto

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.util.UUID

private const val NON_BLANK_PATTERN = "[\\s\\S]*\\S[\\s\\S]*"

@Schema(name = "DeckInput")
data class DeckInput(
    @field:Pattern(regexp = NON_BLANK_PATTERN)
    @param:JsonProperty("name")
    val name: String,
    @param:JsonProperty("description")
    val description: String? = null,
)

@Schema(name = "Deck")
data class Deck(
    @param:JsonProperty("id")
    val id: UUID,
    @field:Pattern(regexp = NON_BLANK_PATTERN)
    @param:JsonProperty("name")
    val name: String,
    @param:JsonProperty("description")
    val description: String? = null,
)

enum class CardTypeDto {
    MEANING,
    CLOZE,
    LISTENING,
    SPEAKING,
}

enum class CardKindDto {
    WORD,
    PHRASE,
    COLLOCATION,
    PHRASAL_VERB,
    IDIOM,
    PATTERN,
    PHONEME,
    CONNECTED_SPEECH,
}

@Schema(name = "CardInput")
data class CardInput(
    @field:Size(min = 1, max = 4)
    @field:ArraySchema(
        arraySchema =
            Schema(
                description = "Chỉ dùng khi tạo thẻ. Giữ thứ tự lựa chọn. Lặp loại thẻ trả 400 INVALID_REQUEST.",
            ),
        minItems = 1,
        maxItems = 4,
    )
    @param:JsonProperty("cardTypes")
    val cardTypes: List<CardTypeDto>? = null,
    @field:Pattern(regexp = NON_BLANK_PATTERN)
    @param:JsonProperty("front")
    val front: String,
    @field:Pattern(regexp = NON_BLANK_PATTERN)
    @param:JsonProperty("back")
    val back: String,
    @field:Pattern(regexp = NON_BLANK_PATTERN)
    @param:JsonProperty("lemma")
    val lemma: String,
    @param:JsonProperty("kind")
    val kind: CardKindDto,
    @param:JsonProperty("ipa")
    val ipa: String? = null,
    @param:JsonProperty("meaningVi")
    val meaningVi: String? = null,
    @param:JsonProperty("definitionEn")
    val definitionEn: String? = null,
    @param:JsonProperty("example")
    val example: String? = null,
    @param:JsonProperty("collocations")
    val collocations: List<String>? = null,
    @param:JsonProperty("commonMistake")
    val commonMistake: String? = null,
    @param:JsonProperty("memoryHook")
    val memoryHook: String? = null,
)

@Schema(name = "Card")
data class Card(
    @param:JsonProperty("id")
    val id: UUID,
    @param:JsonProperty("itemId")
    val itemId: UUID,
    @param:JsonProperty("cardType")
    val cardType: CardTypeDto,
    @field:Pattern(regexp = NON_BLANK_PATTERN)
    @param:JsonProperty("front")
    val front: String,
    @field:Pattern(regexp = NON_BLANK_PATTERN)
    @param:JsonProperty("back")
    val back: String,
    @field:Pattern(regexp = NON_BLANK_PATTERN)
    @param:JsonProperty("lemma")
    val lemma: String,
    @param:JsonProperty("kind")
    val kind: CardKindDto,
    @param:JsonProperty("ipa")
    val ipa: String? = null,
    @param:JsonProperty("meaningVi")
    val meaningVi: String? = null,
    @param:JsonProperty("definitionEn")
    val definitionEn: String? = null,
    @param:JsonProperty("example")
    val example: String? = null,
    @param:JsonProperty("collocations")
    val collocations: List<String>? = null,
    @param:JsonProperty("commonMistake")
    val commonMistake: String? = null,
    @param:JsonProperty("memoryHook")
    val memoryHook: String? = null,
)

@Schema(name = "VocabularyProblemDetail", description = "Lỗi quản lý bộ thẻ và thẻ theo RFC 9457")
data class VocabularyProblemDetail(
    @param:JsonProperty("type")
    val type: String? = null,
    @param:JsonProperty("title")
    val title: String? = null,
    @param:JsonProperty("status")
    val status: Int? = null,
    @param:JsonProperty("detail")
    val detail: String? = null,
    @param:JsonProperty("errorCode")
    val errorCode: VocabularyErrorCode? = null,
)

enum class VocabularyErrorCode {
    UNAUTHENTICATED,
    VOCABULARY_NOT_FOUND,
    VOCABULARY_DUPLICATE_ITEM,
    INVALID_REQUEST,
    INTERNAL_ERROR,
}
