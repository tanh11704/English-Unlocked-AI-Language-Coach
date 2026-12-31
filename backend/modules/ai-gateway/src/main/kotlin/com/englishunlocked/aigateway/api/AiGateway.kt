package com.englishunlocked.aigateway.api

enum class AiTask {
    OUTPUT_REPAIR,
    GRAMMAR_CORRECT,
    CHAT_FAST,
    TUTOR_EXPLAIN,
    ERROR_EXTRACT,
    CARD_GENERATE,
    QUIZ_GENERATE,
    PRACTICE_GRADE,
    TOPIC_ANALYZE,
    PREP_PACK,
    SHADOW_SCRIPT,
    CHUNKING,
    MODERATION,
    INTERVIEW,
    SESSION_EVALUATE,
    INTERVIEW_EVALUATE,
    SYSTEM_DESIGN_EVALUATE,
    CURRICULUM_PLAN,
    MEMORY_SUMMARIZE,
    EMBED,
    STT,
    STT_LIVE,
    TTS,
    REALTIME_VOICE,
    PRONUNCIATION,
}

data class AiRequest(
    val task: AiTask,
    val promptRef: String,
    val userId: java.util.UUID? = null,
    val vars: Map<String, String> = emptyMap(),
)

internal val AiRequest.isPersonality: Boolean
    get() = promptRef.startsWith("personality/")

interface AiGateway {
    fun execute(request: AiRequest): String?
}
