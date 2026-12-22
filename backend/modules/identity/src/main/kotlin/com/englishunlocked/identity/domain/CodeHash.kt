package com.englishunlocked.identity.domain

@JvmInline
value class CodeHash(
    val value: String,
) {
    override fun toString(): String = "CodeHash(***)"
}
