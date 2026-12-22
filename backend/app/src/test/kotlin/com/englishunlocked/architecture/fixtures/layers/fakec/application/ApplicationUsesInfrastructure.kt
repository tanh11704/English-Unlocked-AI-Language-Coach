package com.englishunlocked.architecture.fixtures.layers.fakec.application

import com.englishunlocked.architecture.fixtures.layers.fakec.infrastructure.FakeCRepository

class ApplicationUsesInfrastructure(
    val repository: FakeCRepository = FakeCRepository(),
)
