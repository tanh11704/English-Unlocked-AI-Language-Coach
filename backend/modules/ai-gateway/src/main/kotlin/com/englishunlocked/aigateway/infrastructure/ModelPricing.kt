package com.englishunlocked.aigateway.infrastructure

import com.englishunlocked.aigateway.application.ModelRoute
import com.englishunlocked.aigateway.domain.TokenRates
import tools.jackson.databind.json.JsonMapper

private val mapper = JsonMapper.builder().build()

internal fun ModelRoute.tokenRates(): TokenRates {
    val prices = mapper.readTree(params)
    return TokenRates(
        prices.required("input_usd_per_million").asString().toBigDecimal(),
        prices.required("output_usd_per_million").asString().toBigDecimal(),
    )
}
