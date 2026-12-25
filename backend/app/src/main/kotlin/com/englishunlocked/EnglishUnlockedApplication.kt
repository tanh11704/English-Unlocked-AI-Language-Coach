package com.englishunlocked

import org.jobrunr.spring.autoconfigure.JobRunrAutoConfiguration
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication(exclude = [JobRunrAutoConfiguration::class])
class EnglishUnlockedApplication

@Suppress("SpreadOperator")
fun main(args: Array<String>) {
    runApplication<EnglishUnlockedApplication>(*args)
}
