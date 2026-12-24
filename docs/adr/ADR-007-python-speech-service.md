# ADR-007 · Python Speech Service từ Phase 3

- Trạng thái: Đã chấp nhận, chưa triển khai
- Cập nhật: 28/11/2026

## Bối cảnh
Phân tích âm thanh nâng cao như forced alignment và cao độ có sẵn công cụ tốt trong Python (MFA, Parselmouth, librosa). JVM không có lựa chọn tương đương.

## Quyết định
Từ Phase 3, thêm một service Python riêng cho phân tích âm thanh. Trước đó, backend chỉ dùng provider bên ngoài. Nghiệp vụ và dữ liệu học tập vẫn thuộc backend Kotlin.

## Hệ quả
- MVP không phải vận hành thêm service.
- Khi thêm service, cần contract, timeout và cách xử lý khi service lỗi.
- Audio của người học đi qua thêm một thành phần, nên phải áp dụng cùng quy tắc riêng tư và không log audio.
