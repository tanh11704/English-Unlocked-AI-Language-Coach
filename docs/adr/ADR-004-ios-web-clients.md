# ADR-004 · SwiftUI cho iOS và Next.js cho web, phát triển song song

- Trạng thái: Đã chấp nhận, thay Flutter
- Cập nhật: 24/12/2026

## Bối cảnh
Bản đầu chọn Flutter cho mobile. Luyện nói và nghe cần kiểm soát tốt micro và âm thanh trên iOS, còn đọc, viết và học trên máy tính hợp với web.

| Ngày | Thay đổi |
|---|---|
| 20/12/2026 | Thay Flutter bằng Swift/SwiftUI và Next.js. Android dùng PWA trong MVP |
| 22/12/2026 | Tạm dừng web để tập trung vào iOS |
| 24/12/2026 | Bỏ quyết định tạm dừng. Web và iOS phát triển song song. Web chỉ cần responsive, không bắt buộc PWA. App Android dựng sau |

## Quyết định
- iOS dùng Swift/SwiftUI, code ở `apps/ios`.
- Web dùng Next.js + TypeScript, code ở `apps/web`, responsive trên điện thoại và máy tính. PWA không phải yêu cầu.
- Hai client phát triển song song, dùng chung [OpenAPI](../../api/API_SPEC.yaml) và design token.
- App Android sẽ được dựng sau. Công nghệ và thời điểm chưa chốt. Trong lúc chờ, người dùng Android học qua trình duyệt.

## Hệ quả
- Màn hình web phải dùng tốt ở cỡ điện thoại, và micro phải hoạt động trong tab trình duyệt trên Android thật. Dùng ba phần "Micro", "Từ chối quyền" và "Micro bận" của checklist [EUALC-23](../specs/EUALC-23.md) trong tab Chrome, không cần cài PWA. **Chưa kiểm chứng:** repo chưa có kết quả trên máy thật.
- Manifest và service worker đã làm trong EUALC-23 được giữ nguyên, nhưng tính năng mới không cần hỗ trợ cài đặt PWA.
- Mỗi tính năng cần tính công cho hai client. Nếu một bên ra sau, story phải ghi rõ phần chênh lệch.
- Logic nghiệp vụ nằm ở backend. Ngoại lệ là FSRS offline trên iOS, xem [ADR-008](ADR-008-fsrs-kotlin-swift.md).
- Tiến độ và lịch ôn sẽ nằm ở server khi các tính năng này được làm. Khi đó, người học đổi client sẽ tiếp tục từ dữ liệu đã đồng bộ.
- Ôn offline mới được quyết định cho iOS và chưa hiện thực. Khi có tính năng ôn, người học trên web, gồm cả Android, sẽ cần mạng, cho đến khi có quyết định khác.
- Khi dựng app Android, cần cập nhật ADR này về công nghệ, client sinh từ OpenAPI và cách ôn offline.
- Số liệu từ app iOS không đại diện cho người dùng Android. Nên dựa vào dữ liệu web trên Android và phản hồi trực tiếp của nhóm này.
- CI hiện chưa chạy lint, test và build cho web. Khi phát triển song song, đây là khoảng trống cần bổ sung.
