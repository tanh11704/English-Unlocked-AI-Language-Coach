package com.englishunlocked.platform.privacy

object PiiMasker {
    private val email = Regex("""(?<![^\s@<>"',;:=()])[^\s@<>"',;:=()]++@[^\s@<>"',;:()]+""")
    private val phone = Regex("""(?<![\w])(?:\+\d|0)(?:[ .()-]?\d){8,14}(?!\d)""")

    fun mask(message: String): String = phone.replace(email.replace(message, "[email]"), "[phone]")
}
