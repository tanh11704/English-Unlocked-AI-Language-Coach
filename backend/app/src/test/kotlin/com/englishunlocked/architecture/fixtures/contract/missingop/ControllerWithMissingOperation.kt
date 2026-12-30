package com.englishunlocked.architecture.fixtures.contract.missingop

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@Tag(name = "Fixture")
class ControllerWithMissingOperation {
    @GetMapping("/missing-op")
    fun missingOperation() = Unit

    @PostMapping("/blank-op")
    @Operation(operationId = "  ")
    fun blankOperationId() = Unit
}
