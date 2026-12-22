package com.englishunlocked.architecture.fixtures.contract.extramapping

import com.englishunlocked.architecture.fixtures.contract.api.FakeOrdersApi
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/shadow")
class ControllerWithClassMapping : FakeOrdersApi {
    override fun getOrder(): String = "order"
}
