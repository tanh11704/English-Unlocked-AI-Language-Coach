# ADR-008 · FSRS bằng Kotlin, port sang Swift, chung test vector

- Trạng thái: Đã chấp nhận, chưa hiện thực. Thay bản port Dart bằng Swift
- Cập nhật: 24/12/2026

## Bối cảnh
Lịch ôn phải ổn định, tính lại được và không phụ thuộc AI. Người học trên iOS cần ôn được khi mất mạng. Bản port Dart không còn phù hợp sau khi bỏ Flutter ([ADR-004](ADR-004-ios-web-clients.md)).

## Quyết định
- Engine FSRS ở backend viết bằng Kotlin, là hàm thuần và không gọi LLM.
- iOS có bản port Swift cho ôn offline. Hai bản dùng cùng phiên bản và tham số.
- Chỉ đổi ngôn ngữ port. Phiên bản FSRS-5 và tham số mặc định theo [FSRS SPEC](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/66030) giữ nguyên.
- Hai bản phải đạt 100% bộ vector chung `tests/fsrs/vectors.json`, sai số tối đa 1e-6.
- Client tính `due` tạm thời. Khi đồng bộ, server replay các lượt ôn theo `reviewedAt` và trả về trạng thái chuẩn. `clientReviewId` chống tính trùng khi gửi lại.

## Hệ quả
- Ôn tập không phụ thuộc AI. Khi xong EUALC-32 và phần ôn offline, iOS còn ôn được khi mất mạng.
- Ngày ôn trên máy có thể đổi sau đồng bộ, nhưng các lượt ôn đã đồng bộ đều được server giữ và tính vào lịch. Nếu hai thiết bị cùng ôn một thẻ, server replay cả hai.
- Mọi thay đổi FSRS phải cập nhật cả Kotlin và Swift.
- Hội thoại không gọi scheduler. Luyện tập cũng không gọi, trừ quy tắc `practiceCountsAsReview` trong FSRS SPEC §7. Mastery do server tính từ bằng chứng học tập, client không suy ra từ FSRS.
- Bộ vector chỉ chứng minh hai bản tính giống nhau, không chứng minh hiệu quả ghi nhớ.
- **Chưa kiểm chứng:** bộ vector và hai engine chưa có, thuộc [EUALC-32](https://tanh11704.atlassian.net/browse/EUALC-32). Chưa được phát hành ôn offline trước khi hai bản đều đạt.
- Chưa quyết định: cách xử lý khi đồng hồ thiết bị sai và cách ôn offline trên web.
