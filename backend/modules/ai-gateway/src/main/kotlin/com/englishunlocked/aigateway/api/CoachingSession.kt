package com.englishunlocked.aigateway.api

import com.englishunlocked.aigateway.domain.CoachingSafety
import com.englishunlocked.aigateway.domain.CoachingSafety.SUPPORT_TURNS
import com.englishunlocked.aigateway.domain.CoachingSafety.flag

/** One snapshot per conversation. Advance once per learner turn, never per provider retry. */
class CoachingSession(
    val seriousMode: Boolean = false,
    val turnsSinceFrustration: Int = SUPPORT_TURNS,
) {
    init {
        require(turnsSinceFrustration >= 0)
    }

    fun nextTurn(signals: Map<String, String>): CoachingSession =
        CoachingSession(
            seriousMode || signals.flag("seriousMode"),
            if (CoachingSafety.needsSupport(signals)) 0 else turnsSinceFrustration.coerceAtMost(SUPPORT_TURNS - 1) + 1,
        )

    fun variables(): Map<String, String> =
        mapOf("seriousMode" to seriousMode.toString(), "turnsSinceFrustration" to turnsSinceFrustration.toString())

    internal fun effectiveLevel(signals: Map<String, String>): Int {
        val level = signals.getValue("roastLevel").toInt()
        require(level in 0..MAX_LEVEL)
        val locked = seriousMode || signals.flag("interview") || turnsSinceFrustration < SUPPORT_TURNS
        return if (locked || CoachingSafety.needsSupport(signals)) 0 else level
    }

    private companion object {
        const val MAX_LEVEL = 3
    }
}
