package com.englishunlocked.identity.infrastructure.mail

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
import java.util.concurrent.ThreadPoolExecutor

/**
 * Executor riêng cho thư đăng ký: có giới hạn, đầy thì từ chối (outbox bỏ thư và ghi log),
 * không chạy trên thread của request. Khi app tắt chờ gửi nốt tối đa 20 giây.
 * `defaultCandidate = false` để Spring Boot vẫn tạo applicationTaskExecutor mặc định.
 */
@Configuration(proxyBeanMethods = false)
class RegistrationMailExecutorConfig {
    @Bean(name = [BEAN_NAME], defaultCandidate = false)
    fun registrationMailExecutor(): ThreadPoolTaskExecutor =
        ThreadPoolTaskExecutor().apply {
            corePoolSize = THREADS
            maxPoolSize = THREADS
            queueCapacity = QUEUE_CAPACITY
            setThreadNamePrefix("registration-mail-")
            setRejectedExecutionHandler(ThreadPoolExecutor.AbortPolicy())
            setWaitForTasksToCompleteOnShutdown(true)
            setAwaitTerminationSeconds(SHUTDOWN_WAIT_SECONDS)
        }

    companion object {
        const val BEAN_NAME = "registrationMailExecutor"
        private const val THREADS = 2
        private const val QUEUE_CAPACITY = 100
        private const val SHUTDOWN_WAIT_SECONDS = 20
    }
}
