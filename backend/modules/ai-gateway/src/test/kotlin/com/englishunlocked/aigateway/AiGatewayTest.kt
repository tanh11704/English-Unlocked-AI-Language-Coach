package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.api.AiGateway
import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.application.DefaultAiGateway
import com.englishunlocked.aigateway.application.ModelRoute
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AiGatewayTest {
    @Test
    fun executesRequestedTask() {
        val request = AiRequest(AiTask.GRAMMAR_CORRECT, "fixture")
        val route = ModelRoute("fake", "fixture-model")
        val tasks = mutableListOf<AiTask>()
        val calls = mutableListOf<Pair<ModelRoute, AiRequest>>()
        val gateway: AiGateway =
            DefaultAiGateway(
                router = {
                    tasks.add(it)
                    route
                },
                provider = { selected, input ->
                    calls.add(selected to input)
                    "{}"
                },
            )

        val result = gateway.execute(request)

        tasks shouldBe listOf(request.task)
        calls shouldBe listOf(route to request)
        result shouldBe "{}"
    }
}
