package com.englishunlocked.vocabulary.infrastructure

import com.englishunlocked.vocabulary.domain.Card
import com.englishunlocked.vocabulary.domain.CardContent
import com.englishunlocked.vocabulary.domain.CardId
import com.englishunlocked.vocabulary.domain.CardType
import com.englishunlocked.vocabulary.domain.ItemId
import com.englishunlocked.vocabulary.domain.ItemKind
import com.englishunlocked.vocabulary.domain.StudyNotes
import com.englishunlocked.vocabulary.infrastructure.jooq.Tables.CARD
import org.jooq.DSLContext
import org.jooq.JSONB
import org.jooq.Record
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import com.englishunlocked.vocabulary.infrastructure.jooq.Tables.VOCABULARY_ITEM as ITEM

@Component
class CardRecordMapper(
    private val json: JsonMapper,
) {
    private fun text(value: JSONB): String = json.readTree(value.data()).get("text").asString()

    fun toCard(row: Record): Card {
        val notes =
            StudyNotes(
                row[ITEM.IPA],
                row[ITEM.MEANING_VI],
                row[ITEM.DEFINITION_EN],
                json.readTree(row[ITEM.EXAMPLES].data()).get(0)?.asString(),
                row[ITEM.COLLOCATIONS].toList(),
                row[ITEM.COMMON_MISTAKE]?.let(::text),
                row[ITEM.MEMORY_HOOK],
            )
        return Card(
            CardId(row[CARD.ID]),
            ItemId(row[ITEM.ID]),
            CardContent(
                text(row[CARD.FRONT]),
                text(row[CARD.BACK]),
                row[ITEM.LEMMA],
                ItemKind.valueOf(row[ITEM.KIND]),
                notes,
            ),
            CardType.valueOf(row[CARD.CARD_TYPE]),
        )
    }

    fun encode(text: String) = JSONB.valueOf(json.writeValueAsString(mapOf("text" to text)))

    fun itemFields(
        db: DSLContext,
        content: CardContent,
    ) = db.newRecord(ITEM).apply {
        lemma = content.lemma
        kind = content.kind.name
        ipa = content.notes.ipa
        meaningVi = content.notes.meaningVi
        definitionEn = content.notes.definitionEn
        examples = JSONB.valueOf(json.writeValueAsString(listOfNotNull(content.notes.example)))
        collocations = content.notes.collocations.toTypedArray()
        commonMistake = content.notes.commonMistake?.let(::encode)
        memoryHook = content.notes.memoryHook
    }
}
