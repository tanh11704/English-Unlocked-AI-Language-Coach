package com.englishunlocked.identity.infrastructure.persistence

import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.context.annotation.Bean
import org.springframework.transaction.support.TransactionOperations
import javax.sql.DataSource

/**
 * Chỉ khi app không có DataSource (vd. test log không cần DB): cấp TransactionOperations không transaction
 * để context khởi động và AuthStartupCheck báo lỗi cấu hình rõ ràng. Khi có DataSource, bean này không tồn tại
 * nên thiếu TransactionTemplate thật sẽ làm app không khởi động (T1). Profile prod/dev bắt buộc DataSource.
 */
@AutoConfiguration(
    afterName = [
        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
        "org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration",
    ],
)
class NoDatabaseTransactionAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(DataSource::class, TransactionOperations::class)
    fun noDatabaseTransactionOperations(): TransactionOperations = TransactionOperations.withoutTransaction()
}
