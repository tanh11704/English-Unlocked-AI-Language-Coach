package com.englishunlocked.identity.api

import java.util.UUID

interface IdentityQueries {
    fun userExists(id: UUID): Boolean
}
