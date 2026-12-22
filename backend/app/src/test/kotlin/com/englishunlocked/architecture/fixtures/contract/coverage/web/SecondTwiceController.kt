package com.englishunlocked.architecture.fixtures.contract.coverage.web

import com.englishunlocked.architecture.fixtures.contract.coverage.api.TwiceImplementedApi
import org.springframework.web.bind.annotation.RestController

@RestController
class SecondTwiceController : TwiceImplementedApi {
    override fun getTwiceImplemented(): String = "SecondTwiceController"
}
