package com.englishunlocked.srs.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import java.time.Instant

class FsrsVectorTest {
    @Test
    fun replaysReferenceSequences() {
        val vectors =
            requireNotNull(
                javaClass.getResourceAsStream("/fsrs/vectors.json"),
            ).use { JsonMapper().readTree(it) }
        val start = Instant.ofEpochSecond(vectors.required("start").asLong())
        val cases = vectors.required("cases")
        assertEquals(18, cases.size())
        var count = 0
        for (case in cases) {
            val retention = case.required("retention").asDouble()
            var now = start
            var card = FsrsCard(start)
            for ((index, expected) in case.required("reviews").withIndex()) {
                val label = "${case.required("name").asString()} retention=$retention review=${index + 1}"
                now = now.plusSeconds(expected.required("elapsedSeconds").asLong())
                val rating = Rating.entries[expected.required("rating").asInt() - 1]
                val result = card.review(rating, now, retention, expected.required("draw").asDouble())
                card = result.card
                assertEquals(expected.required("state").asString(), card.state.name, label)
                assertEquals(expected.required("step").takeUnless { it.isNull }?.asInt(), card.step, label)
                assertEquals(expected.required("due").asLong(), card.due.epochSecond, label)
                assertEquals(expected.required("difficulty").asDouble(), requireNotNull(card.difficulty), 1e-6, label)
                assertEquals(expected.required("stability").asDouble(), requireNotNull(card.stability), 1e-6, label)
                assertEquals(expected.required("retrievability").asDouble(), result.retrievabilityBefore, 1e-6, label)
                count++
            }
        }
        assertEquals(96, count)
    }
}
