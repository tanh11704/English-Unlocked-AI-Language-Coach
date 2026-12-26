package com.englishunlocked.identity.application

fun interface RefreshSessionUseCase {
    fun refresh(token: String): TokenPair?
}
