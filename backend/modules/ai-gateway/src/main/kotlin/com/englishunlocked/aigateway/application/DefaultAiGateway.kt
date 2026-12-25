package com.englishunlocked.aigateway.application

import com.englishunlocked.aigateway.api.AiGateway
import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask

data class ModelRoute(
    val provider: String,
    val model: String,
    val params: String = "{}",
)

fun interface ModelRouter {
    fun route(task: AiTask): ModelRoute?
}

class DefaultAiGateway(
    private val router: ModelRouter,
    private val provider: (ModelRoute, AiRequest) -> String,
) : AiGateway {
    override fun execute(request: AiRequest): String? {
        val route = router.route(request.task) ?: return null
        return provider(route, request)
    }
}
