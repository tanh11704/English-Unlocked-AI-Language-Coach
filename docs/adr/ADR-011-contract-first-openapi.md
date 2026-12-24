# ADR-011 · OpenAPI contract-first

- Trạng thái: Đã chấp nhận
- Cập nhật: 20/12/2026

## Bối cảnh
Backend, web và iOS dùng ba ngôn ngữ khác nhau. Viết tay kiểu dữ liệu ở từng nơi dễ làm contract lệch nhau.

## Quyết định
[API_SPEC.yaml](../../api/API_SPEC.yaml) là nguồn duy nhất của HTTP API. Sửa spec trước, sinh lại code rồi mới triển khai.

| Nơi dùng | Công cụ |
|---|---|
| Backend | openapi-generator sinh interface Kotlin |
| Web | openapi-typescript sinh kiểu, openapi-fetch gọi API |
| iOS | swift-openapi-generator sinh client khi build |

## Hệ quả
- Controller thiếu endpoint sẽ không compile (C1 giữ điều kiện này). C2–C3 chặn endpoint ngoài spec. C4 yêu cầu mỗi interface sinh ra có đúng một controller.
- CI dùng oasdiff để làm đỏ PR có thay đổi phá vỡ tương thích, trừ khi có nhãn `breaking-change-approved`.
- Không sửa tay code sinh ra.
- Các trường như rating, `reviewedAt` và `due` phải có cùng ý nghĩa trên mọi client, nên cần mô tả rõ trong spec.
