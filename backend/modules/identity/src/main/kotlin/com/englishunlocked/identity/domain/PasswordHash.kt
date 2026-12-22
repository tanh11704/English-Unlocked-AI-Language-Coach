package com.englishunlocked.identity.domain

@JvmInline
value class PasswordHash(
    val value: String,
) {
    override fun toString(): String = "PasswordHash(***)"
}
