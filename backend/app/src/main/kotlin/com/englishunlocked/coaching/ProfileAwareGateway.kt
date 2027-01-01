package com.englishunlocked.coaching

import com.englishunlocked.aigateway.api.AiGateway
import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.api.isPersonality
import com.englishunlocked.learner.api.CoachingPreferencesQueries
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Lazy
import org.springframework.context.annotation.Primary
import org.springframework.stereotype.Component

@Component
@Primary
@Lazy
@ConditionalOnProperty(name = ["ai.provider.enabled"], havingValue = "true", matchIfMissing = true)
class ProfileAwareGateway(
    @Qualifier("aiGateway") private val delegate: AiGateway,
    private val profiles: CoachingPreferencesQueries,
) : AiGateway {
    override fun execute(request: AiRequest): String? = delegate.execute(request.withSavedPreferences())

    // Take one snapshot before the provider handles retries or output repair.
    private fun AiRequest.withSavedPreferences(): AiRequest {
        val learnerId = userId?.takeIf { task == AiTask.CHAT_FAST && isPersonality }
        val saved = learnerId?.let(profiles::coachingPreferences) ?: return this
        return copy(
            vars = vars + mapOf("personalityId" to saved.personalityId, "roastLevel" to saved.roastLevel.toString()),
        )
    }
}
