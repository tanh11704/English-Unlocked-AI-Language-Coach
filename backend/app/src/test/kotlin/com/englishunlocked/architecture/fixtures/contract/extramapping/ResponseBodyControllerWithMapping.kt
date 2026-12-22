package com.englishunlocked.architecture.fixtures.contract.extramapping

import com.englishunlocked.architecture.fixtures.contract.api.FakeOrdersApi
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ResponseBody

@Controller
@ResponseBody
class ResponseBodyControllerWithMapping : FakeOrdersApi {
    override fun getOrder(): String = "order"

    @GetMapping("/legacy")
    fun legacy(id: String): String = "legacy-$id"
}
