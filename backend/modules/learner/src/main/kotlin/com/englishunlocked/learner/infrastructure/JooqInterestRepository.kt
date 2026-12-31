package com.englishunlocked.learner.infrastructure

import com.englishunlocked.learner.application.InterestRepository
import com.englishunlocked.learner.domain.Interests
import com.englishunlocked.learner.domain.LearnerId
import org.jooq.DSLContext
import org.springframework.beans.factory.ObjectProvider
import org.springframework.stereotype.Repository
import com.englishunlocked.learner.infrastructure.jooq.Tables.LEARNER_INTEREST as INTEREST

@Repository
class JooqInterestRepository(
    private val contexts: ObjectProvider<DSLContext>,
) : InterestRepository {
    override fun find(id: LearnerId): Interests? {
        val rows =
            contexts
                .getObject()
                .selectFrom(INTEREST)
                .where(INTEREST.USER_ID.eq(id.value))
                .fetch()
        if (rows.isEmpty()) return null
        val tags = rows.mapNotNull { it.tag }.toSet() - CUSTOM
        return Interests(tags, rows.firstNotNullOfOrNull { it.customText })
    }

    override fun replace(
        id: LearnerId,
        interests: Interests,
    ) {
        val db = contexts.getObject()
        // Hai lần lưu đầu tiên cũng cần tuần tự hóa khi chưa có dòng để khóa.
        db.execute("select pg_advisory_xact_lock(?)", id.value.leastSignificantBits)
        db.deleteFrom(INTEREST).where(INTEREST.USER_ID.eq(id.value)).execute()
        val insert = db.insertInto(INTEREST, INTEREST.USER_ID, INTEREST.TAG, INTEREST.CUSTOM_TEXT)
        interests.tags.forEach { insert.values(id.value, it, null as String?) }
        interests.customText?.let { insert.values(id.value, CUSTOM, it) }
        insert.execute()
    }

    private companion object {
        const val CUSTOM = "custom"
    }
}
