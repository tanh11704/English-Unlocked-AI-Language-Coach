package com.englishunlocked.architecture.fixtures.contract.nocontract

import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.ResponseBody

@Controller
@ResponseBody
class ResponseBodyControllerWithoutContract {
    fun orphan(id: String): String = "orphan-$id"
}
