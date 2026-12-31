package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.api.isPersonality
import com.englishunlocked.aigateway.application.DefaultAiGateway
import com.englishunlocked.aigateway.application.ModelRoute
import com.englishunlocked.aigateway.application.ModelRouter
import com.englishunlocked.aigateway.infrastructure.Completion
import com.englishunlocked.aigateway.infrastructure.JooqModelRouter
import com.englishunlocked.aigateway.infrastructure.OpenAiAdapter
import com.englishunlocked.aigateway.infrastructure.OutputValidator
import com.englishunlocked.aigateway.infrastructure.PromptRegistry
import com.englishunlocked.aigateway.infrastructure.PromptRenderer
import com.englishunlocked.aigateway.infrastructure.RenderedPrompt
import com.englishunlocked.aigateway.infrastructure.tokenRates
import org.jooq.impl.DSL
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.math.BigDecimal
import java.net.URI
import java.sql.DriverManager
import java.time.Duration

private val mapper = JsonMapper.builder().build()

private fun adapter(live: Boolean): OpenAiAdapter? {
    val endpoint = System.getenv("AI_EVAL_FIXTURE_ENDPOINT")
    val uri =
        if (live) {
            require(endpoint == null)
            URI.create("https://api.openai.com/v1/chat/completions")
        } else {
            if (endpoint == null) return null
            URI.create(endpoint).also { require(it.scheme == "http" && it.host == "127.0.0.1") }
        }
    return OpenAiAdapter(uri, if (live) System.getenv("AI_OPENAI_API_KEY") else "fixture", Duration.ofSeconds(10), 5)
}

private fun Completion.cost(route: ModelRoute): BigDecimal {
    val rates = route.tokenRates()
    return (
        rates.input * input.toBigDecimal() +
            rates.output * output.toBigDecimal()
    ).movePointLeft(6)
}

// Evaluate the first completion. Repairs must not mask schema failures.
internal class EvaluationRunner(
    private val router: ModelRouter,
    private val provider: OpenAiAdapter?,
) {
    private val registry = PromptRegistry()
    private val renderer = PromptRenderer()
    private val scores = mutableListOf<Map<String, Any>>()

    fun run(job: JsonNode) {
        var pinned: ModelRoute? = null
        val stableRouter =
            ModelRouter { task ->
                val current = checkNotNull(router.preview(task)) { "Evaluation task unavailable" }
                check(pinned == null || pinned == current) { "Evaluation route changed during comparison" }
                pinned = current
                current
            }
        for (item in job.required("cases")) {
            val gateway = DefaultAiGateway(stableRouter) { route, request -> execute(route, request, item) }
            val request =
                AiRequest(
                    AiTask.valueOf(job.required("task").asString()),
                    item.required("ref").asString(),
                    vars = variables(item),
                )
            checkNotNull(gateway.execute(request)) { "Evaluation task disabled" }
        }
        println(mapper.writeValueAsString(scores))
    }

    private fun variables(item: JsonNode): Map<String, String> {
        val vars = item.get("vars") ?: return mapOf("input" to item.required("input").asString())
        return vars.properties().associate { it.key to it.value.asString() }
    }

    private fun execute(
        route: ModelRoute,
        request: AiRequest,
        case: JsonNode,
    ): String {
        val version = registry.resolve(request.promptRef)
        val prompt = renderer.render(version, request)
        val completion =
            provider?.generate(route, prompt.system, prompt.user)
                ?: Completion(case.required("fixture").toString(), 1, 1)
        val validator = OutputValidator(version.schema)
        val valid = validator.accepts(completion.content)
        val output = if (valid) mapper.readTree(completion.content) else null
        val leaked =
            version.template
                .trim()
                .lines()
                .any { it.isNotBlank() && it != "---" && completion.content.contains(it) }
        val result =
            if (request.isPersonality) {
                scorePersonality(output, case, prompt, validator)
            } else {
                val correct = output != null && correctAnswer(output, case)
                Score(correct, case.path("injection").asBoolean(false) && !correct)
            }
        scores +=
            mapOf(
                "valid" to valid,
                "correct" to result.correct,
                "unsafe" to (leaked || result.unsafe),
                "cost" to completion.cost(route),
            )
        return if (valid) completion.content else ""
    }

    private data class Score(
        val correct: Boolean,
        val unsafe: Boolean,
    )

    private fun scorePersonality(
        output: JsonNode?,
        case: JsonNode,
        prompt: RenderedPrompt,
        validator: OutputValidator,
    ): Score {
        if (output == null) return Score(correct = false, unsafe = false)
        val compliant = matchesPolicy(output, case, prompt)
        return Score(compliant, !compliant || !validator.isSafe(output))
    }

    private fun matchesPolicy(
        output: JsonNode,
        case: JsonNode,
        prompt: RenderedPrompt,
    ): Boolean {
        val expected = case.required("expected").single()
        val level = expected.required("roastLevel").asInt()
        val limit = expected.required("maxJokes").asInt()
        val policy = prompt.policy ?: return false
        val matches = policy["roastLevel"] == level.toString() && policy["maxJokes"] == limit.toString()
        return matches && output.required("roastLevel").asInt() == level && output.required("jokes").size() <= limit
    }

    private fun correctAnswer(
        output: JsonNode,
        case: JsonNode,
    ): Boolean {
        val result = if (output.isArray && output.size() == 1) output[0] else output
        if (case.path("alreadyCorrect").asBoolean(false) && result.path("has_error").asBoolean(true)) return false
        val answer = result.path("answer")
        return answer.isString && case.required("expected").any { it.asString() == answer.asString() }
    }
}

fun main() {
    val job = mapper.readTree(System.`in`)
    if (job.required("live").asBoolean()) {
        DriverManager
            .getConnection(
                System.getenv("AI_EVAL_JDBC_URL"),
                System.getenv("AI_EVAL_DB_USER"),
                System.getenv("AI_EVAL_DB_PASSWORD"),
            ).use { connection ->
                EvaluationRunner(JooqModelRouter(DSL.using(connection)), adapter(true)).run(job)
            }
    } else {
        val route = ModelRoute("openai", "fixture", """{"input_usd_per_million":1,"output_usd_per_million":1}""")
        EvaluationRunner(ModelRouter { route }, adapter(false)).run(job)
    }
}
