package com.englishunlocked.architecture.fixtures.contract.missingtag

import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class ControllerWithoutTag {
    @GetMapping("/no-tag")
    fun ping() = Unit
}

@RestController
@Tag(name = "   ")
class ControllerWithBlankTag {
    @GetMapping("/blank-tag")
    fun ping() = Unit
}
