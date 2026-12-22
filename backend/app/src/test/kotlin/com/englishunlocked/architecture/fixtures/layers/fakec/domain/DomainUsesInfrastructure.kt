package com.englishunlocked.architecture.fixtures.layers.fakec.domain

import com.englishunlocked.architecture.fixtures.layers.fakec.infrastructure.FakeCRepository

class DomainUsesInfrastructure(
    val repository: FakeCRepository = FakeCRepository(),
)
