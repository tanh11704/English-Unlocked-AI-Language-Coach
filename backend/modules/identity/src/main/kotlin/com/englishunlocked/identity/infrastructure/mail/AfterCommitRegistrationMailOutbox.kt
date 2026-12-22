package com.englishunlocked.identity.infrastructure.mail

import com.englishunlocked.identity.application.RegistrationMailOutbox
import com.englishunlocked.identity.application.RegistrationMailSender
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.RegistrationMail
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.core.task.TaskExecutor
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager

/** Gửi thư bất đồng bộ sau khi commit. Lỗi gửi chỉ ghi log (không PII); người dùng bấm gửi lại. */
@Component
class AfterCommitRegistrationMailOutbox(
    private val sender: RegistrationMailSender,
    @Qualifier(RegistrationMailExecutorConfig.BEAN_NAME) private val executor: TaskExecutor,
) : RegistrationMailOutbox {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun enqueue(
        registrationId: RegistrationId,
        mail: RegistrationMail,
    ) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                object : TransactionSynchronization {
                    override fun afterCommit() = dispatch(registrationId, mail)
                },
            )
        } else {
            dispatch(registrationId, mail)
        }
    }

    // Ranh giới cuối: lỗi gửi thư không được làm hỏng nghiệp vụ đã commit.
    // Chỉ log loại lỗi và registrationId; message có thể chứa email nên không ghi.
    @Suppress("TooGenericExceptionCaught")
    private fun dispatch(
        registrationId: RegistrationId,
        mail: RegistrationMail,
    ) {
        try {
            executor.execute {
                try {
                    sender.send(mail)
                } catch (e: Exception) {
                    log.warn(
                        "Gửi thư {} cho lần đăng ký {} thất bại: {}",
                        kind(mail),
                        registrationId.value,
                        e.javaClass.name,
                    )
                }
            }
        } catch (e: Exception) {
            log.warn("Không xếp được thư {} cho lần đăng ký {}: {}", kind(mail), registrationId.value, e.javaClass.name)
        }
    }

    private fun kind(mail: RegistrationMail) = mail.javaClass.simpleName
}
