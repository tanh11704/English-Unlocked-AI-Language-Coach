package com.englishunlocked.architecture.fixtures.contract.nocontract

import org.springframework.web.bind.annotation.RestController

@RestController
class ControllerWithoutContract {
    fun orphan(id: String): String = "orphan-$id"
}
