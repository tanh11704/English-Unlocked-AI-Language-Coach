package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.application.ModelRoute
import com.englishunlocked.aigateway.infrastructure.Completion
import com.englishunlocked.aigateway.infrastructure.OpenAiAdapter
import com.englishunlocked.aigateway.infrastructure.RecordedProvider
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class PromptRegistryTest {
    private val route =
        ModelRoute("openai", "fixture", """{"input_usd_per_million":3,"output_usd_per_million":6}""")
    private val adapter = mockk<OpenAiAdapter>()
    private val provider = RecordedProvider(adapter, mockk(relaxed = true))

    private fun execute(version: String) = provider.execute(route, AiRequest(AiTask.CHAT_FAST, "registry/$version"))

    @Test
    fun loadsMatchingPromptAndSchema() {
        every { adapter.generate(route, match { it.contains("fixture-v1") }, any()) } returns Completion("{}", 1, 1)
        every { adapter.generate(route, match { it.contains("fixture-v2") }, any()) } returns Completion("[]", 1, 1)

        execute("v1") shouldBe "{}"
        execute("v2") shouldBe "[]"
    }

    @Test
    fun rejectsDraft() = assertBlocked("v3")

    @Test
    fun rejectsRetired() = assertBlocked("v4")

    @Test
    fun rejectsUnavailableVersion() = assertBlocked("v5")

    private fun assertBlocked(version: String) {
        every { adapter.generate(any(), any(), any()) } returns Completion("{}", 1, 1)

        assertThrows<IllegalStateException> { execute(version) }
        verify(exactly = 0) { adapter.generate(any(), any(), any()) }
    }
}
