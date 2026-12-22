package com.englishunlocked.architecture.fixtures.contract.coverage.web

import com.englishunlocked.architecture.fixtures.contract.coverage.api.ImplementedApi
import org.springframework.web.bind.annotation.RestController

@RestController
class ImplementedController : ImplementedApi {
    override fun getImplemented(): String = "ImplementedController"
}
