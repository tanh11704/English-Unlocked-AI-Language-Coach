package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.RegistrationMail

/** Gửi thư bất đồng bộ sau khi transaction commit; lỗi gửi không làm hỏng nghiệp vụ. */
fun interface RegistrationMailOutbox {
    /** [registrationId] chỉ để truy vết lỗi gửi trong log, không nằm trong thư. */
    fun enqueue(
        registrationId: RegistrationId,
        mail: RegistrationMail,
    )
}
