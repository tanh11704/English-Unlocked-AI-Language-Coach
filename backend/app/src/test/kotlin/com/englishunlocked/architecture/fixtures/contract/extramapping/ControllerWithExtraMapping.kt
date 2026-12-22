package com.englishunlocked.architecture.fixtures.contract.extramapping

import com.englishunlocked.architecture.fixtures.contract.api.FakeOrdersApi
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class ControllerWithExtraMapping : FakeOrdersApi {
    override fun getOrder(): String = "order"

    @GetMapping("/extra")
    fun extra(id: String): String = "extra-$id"
}
