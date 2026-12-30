package com.englishunlocked.architecture.fixtures.contract.duplicateop

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@Tag(name = "First")
class FirstDuplicateController {
    @GetMapping("/first")
    @Operation(operationId = "duplicateAction")
    fun first() = Unit
}

@RestController
@Tag(name = "Second")
class SecondDuplicateController {
    @GetMapping("/second")
    @Operation(operationId = "duplicateAction")
    fun second() = Unit
}
