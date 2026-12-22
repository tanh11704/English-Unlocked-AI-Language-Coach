package com.englishunlocked.architecture.fixtures.layers.fakec.domain

import com.englishunlocked.architecture.fixtures.layers.fakec.application.FakeCService

class DomainUsesApplication(
    val service: FakeCService = FakeCService(),
)
