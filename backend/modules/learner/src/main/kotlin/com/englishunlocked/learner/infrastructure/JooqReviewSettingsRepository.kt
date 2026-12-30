package com.englishunlocked.learner.infrastructure

import com.englishunlocked.learner.application.ReviewSettingsRepository
import com.englishunlocked.learner.domain.DesiredRetention
import com.englishunlocked.learner.domain.LearnerId
import com.englishunlocked.learner.infrastructure.jooq.Tables.LEARNER_PROFILE
import org.jooq.DSLContext
import org.springframework.beans.factory.ObjectProvider
import org.springframework.stereotype.Repository
import java.time.Clock
import java.time.ZoneOffset

@Repository
class JooqReviewSettingsRepository(
    private val contexts: ObjectProvider<DSLContext>,
    private val clock: Clock,
) : ReviewSettingsRepository {
    override fun find(id: LearnerId): DesiredRetention? =
        contexts
            .getObject()
            .select(LEARNER_PROFILE.DESIRED_RETENTION)
            .from(LEARNER_PROFILE)
            .where(LEARNER_PROFILE.USER_ID.eq(id.value))
            .fetchOne(LEARNER_PROFILE.DESIRED_RETENTION)
            ?.let(DesiredRetention::ofDecimal)

    override fun save(
        id: LearnerId,
        retention: DesiredRetention,
    ) {
        val now = clock.instant().atOffset(ZoneOffset.UTC)
        contexts
            .getObject()
            .insertInto(LEARNER_PROFILE)
            .set(LEARNER_PROFILE.USER_ID, id.value)
            .set(LEARNER_PROFILE.DESIRED_RETENTION, retention.decimal)
            .set(LEARNER_PROFILE.CREATED_AT, now)
            .set(LEARNER_PROFILE.UPDATED_AT, now)
            .onConflict(LEARNER_PROFILE.USER_ID)
            .doUpdate()
            .set(LEARNER_PROFILE.DESIRED_RETENTION, retention.decimal)
            .set(LEARNER_PROFILE.UPDATED_AT, now)
            .execute()
    }
}
