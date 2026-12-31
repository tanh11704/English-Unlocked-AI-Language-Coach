package com.englishunlocked.learner.infrastructure

import com.englishunlocked.learner.api.CoachingPreferences
import com.englishunlocked.learner.application.ProfileRepository
import com.englishunlocked.learner.domain.LearnerId
import com.englishunlocked.learner.domain.Profile
import com.englishunlocked.learner.infrastructure.jooq.Tables.LEARNER_PROFILE
import com.englishunlocked.learner.infrastructure.jooq.Tables.LEARNING_GOAL
import org.jooq.DSLContext
import org.springframework.beans.factory.ObjectProvider
import org.springframework.stereotype.Repository
import java.time.Clock
import java.time.ZoneOffset

@Repository
class JooqProfileRepository(
    private val contexts: ObjectProvider<DSLContext>,
    private val clock: Clock,
) : ProfileRepository {
    override fun coachingPreferences(id: LearnerId): CoachingPreferences? {
        val db = contexts.getObject()
        // A settings-only row is not an onboarded profile.
        return db
            .select(LEARNER_PROFILE.PERSONALITY_ID, LEARNER_PROFILE.ROAST_LEVEL)
            .from(LEARNER_PROFILE)
            .where(LEARNER_PROFILE.USER_ID.eq(id.value))
            .andExists(db.selectOne().from(LEARNING_GOAL).where(LEARNING_GOAL.USER_ID.eq(id.value)))
            .fetchOne { CoachingPreferences(it.value1(), it.value2().toInt()) }
    }

    override fun find(id: LearnerId): Profile? {
        val db = contexts.getObject()
        val row = db.selectFrom(LEARNER_PROFILE).where(LEARNER_PROFILE.USER_ID.eq(id.value)).fetchOne() ?: return null
        val goals =
            db
                .select(LEARNING_GOAL.GOAL)
                .from(LEARNING_GOAL)
                .where(LEARNING_GOAL.USER_ID.eq(id.value))
                .fetchSet(LEARNING_GOAL.GOAL)
        // Only review settings may exist before onboarding; keep profile absent until goals are saved.
        return if (goals.isEmpty()) {
            null
        } else {
            Profile(
                goals,
                row.dailyMinutes,
                row.sourceLanguage,
                row.targetLanguage,
                row.targetLocale,
                row.profession,
                row.techStack?.toList(),
                row.personalityId,
                row.roastLevel.toInt(),
            )
        }
    }

    override fun save(
        id: LearnerId,
        profile: Profile,
    ) {
        val db = contexts.getObject()
        val fields =
            db.newRecord(LEARNER_PROFILE).apply {
                dailyMinutes = profile.dailyMinutes
                sourceLanguage = profile.sourceLanguage
                targetLanguage = profile.targetLanguage
                targetLocale = profile.locale
                profile.personalityId?.let { personalityId = it }
                profile.roastLevel?.let { roastLevel = it.toShort() }
                profession = profile.profession
                techStack = profile.techStack?.toTypedArray()
                updatedAt = clock.instant().atOffset(ZoneOffset.UTC)
            }
        // Upsert giữ khóa dòng đến khi thay thế xong các mục tiêu.
        db
            .insertInto(LEARNER_PROFILE)
            .set(LEARNER_PROFILE.USER_ID, id.value)
            .set(fields)
            .onConflict(LEARNER_PROFILE.USER_ID)
            .doUpdate()
            .set(fields)
            .execute()
        db.deleteFrom(LEARNING_GOAL).where(LEARNING_GOAL.USER_ID.eq(id.value)).execute()
        val insert = db.insertInto(LEARNING_GOAL, LEARNING_GOAL.USER_ID, LEARNING_GOAL.GOAL)
        profile.goals.forEach { insert.values(id.value, it) }
        insert.execute()
    }
}
