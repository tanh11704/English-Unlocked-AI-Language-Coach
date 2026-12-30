# ADR-013 · Kiểm tra ranh giới bằng Spring Modulith, Konsist và ArchUnit

- Trạng thái: Đã chấp nhận
- Cập nhật: 30/12/2026

## Bối cảnh
Trong một modular monolith, code vẫn có thể gọi nhầm lớp nội bộ của module khác. Chỉ dựa vào người review thì dễ bỏ sót, nhất là khi nhiều code do AI agent viết.

## Quyết định
Kiểm tra kiến trúc chạy cùng test và chặn build khi vi phạm.

| Công cụ | Kiểm tra |
|---|---|
| Spring Modulith | Chu trình và truy cập ngoài phần công khai của module (R6) |
| Konsist | `import` trong mã nguồn: `presentation` không dùng `infrastructure`, module chỉ dùng `api` của module khác |
| ArchUnit | Ranh giới module (R1–R5), tầng (L1–L3) và contract OpenAPI code-first (C1–C3) trên bytecode; `OpenApiSpecSyncTest` kiểm tra đồng bộ `api/API_SPEC.yaml` (C4) |

Danh sách luật đầy đủ nằm ở [README của test kiến trúc](../../backend/app/src/test/kotlin/com/englishunlocked/architecture/README.md).

## Hệ quả
- Vi phạm làm đỏ CI, không phụ thuộc người review.
- Luật cần test âm để chứng minh nó bắt được vi phạm. R1–R5, L1–L3 và C1–C4 đã có. Hai luật Konsist và R6 chưa có.
- Module mới phải khai báo phụ thuộc được phép.
- Không tắt hoặc nới luật để qua build. Muốn đổi luật thì đổi quyết định trước.
