package com.englishunlocked.architecture.fixtures.fakea.application

import com.englishunlocked.architecture.fixtures.analytics.api.FakeAnalyticsApi
import com.englishunlocked.architecture.fixtures.fakeb.infrastructure.FakeBRepository
import com.englishunlocked.architecture.fixtures.fakeb.infrastructure.jooq.FakeBRecord

class FakeAViolations(
    val repo: FakeBRepository = FakeBRepository(),
    val record: FakeBRecord = FakeBRecord(),
    val analytics: FakeAnalyticsApi = FakeAnalyticsApi(),
)
