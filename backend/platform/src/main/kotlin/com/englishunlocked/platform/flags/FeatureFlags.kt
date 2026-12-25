package com.englishunlocked.platform.flags

interface FeatureFlags {
    fun enabled(key: String): Boolean

    fun pronunciationProvider(): String
}
