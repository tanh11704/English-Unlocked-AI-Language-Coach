package com.englishunlocked.architecture.fixtures.srs.application

import com.englishunlocked.architecture.fixtures.aigateway.api.FakeAiApi

class FakeSrsViolation(
    val dep: FakeAiApi = FakeAiApi(),
)
