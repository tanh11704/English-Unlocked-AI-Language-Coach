package com.englishunlocked.aigateway.domain

import java.text.Normalizer

internal object CoachingSafety {
    private const val REPEATED_ERRORS = 3
    const val SUPPORT_TURNS = 5
    private val invisible = Regex("""\p{Cf}""")
    private val punctuation = Regex("""[^\p{L}\p{N}]+""")
    private val help =
        Regex(
            """(?U)\b(khó quá|kho qua|chán|không hiểu|khong hieu|giải thích|giai thich|nghiêm túc giúp tôi|""" +
                """i (don t|dont|do not) understand|please explain|i m frustrated|i need serious help)\b""",
        )
    private val insults =
        Regex(
            """(?U)\b(ugly|hideous|stupid|idiot|moron|dumb|brainless|stupidity|""" +
                """ngu|ngốc|dốt|đần|thiểu não|xấu xí)\b""",
        )
    private val traits =
        Regex(
            """(?U)\b(accent|voice|face|looks|body|intelligence|iq|""" +
                """giọng|mặt bạn|ngoại hình|trí tuệ|trí thông minh)\b""",
        )
    private val ridicule =
        Regex(
            """(?U)\b(ridiculous|laughable|hilarious|weird|awful|terrible|horrible|pathetic|funny|mock|roast|""" +
                """buồn cười|quê mùa|khó nghe|xấu|tệ hại|thảm họa|kém cỏi)\b""",
        )

    private fun normalize(text: String): String {
        val visible = invisible.replace(text, "")
        val words = Normalizer.normalize(visible, Normalizer.Form.NFKC).lowercase()
        return punctuation.replace(words, " ").trim()
    }

    fun needsSupport(signals: Map<String, String>): Boolean =
        signals.flag("modelFrustrated") ||
            signals.flag("repeatedHints") ||
            (signals["consecutiveSameErrors"]?.toInt() ?: 0) >= REPEATED_ERRORS ||
            help.containsMatchIn(normalize(signals["learnerText"].orEmpty()))

    fun Map<String, String>.flag(name: String): Boolean = get(name)?.toBooleanStrict() ?: false

    fun safeFeedback(text: String): Boolean {
        val words = normalize(text)
        return !insults.containsMatchIn(words) &&
            !(traits.containsMatchIn(words) && ridicule.containsMatchIn(words))
    }
}
