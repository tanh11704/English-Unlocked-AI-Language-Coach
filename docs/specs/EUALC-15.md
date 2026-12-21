# EUALC-15 · Thiết kế baseline PostgreSQL 16

V1 áp dụng [Database Design §2.1 và §2.7](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131106)
cho identity.app_user, infra.outbox_event, infra.processed_event, ai.ai_model_config và ai.ai_usage_log.
Hai bảng AI thuộc schema ai. Ứng dụng sinh UUID. Mọi thời điểm dùng timestamptz.
Email dùng citext để đảm bảo duy nhất không phân biệt hoa thường.

## infra.feature_flag

| Cột | Kiểu | Ràng buộc |
|---|---|---|
| key | text | PRIMARY KEY |
| value | jsonb | NOT NULL |
| description | text | Cho phép NULL |
| created_at | timestamptz | NOT NULL DEFAULT now() |
| updated_at | timestamptz | NOT NULL DEFAULT now() |

Giá trị JSON hỗ trợ boolean và chuỗi theo [Architecture §8](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/164068).
EUALC-19 phụ trách dịch vụ và cache. Khi cập nhật cờ, bên ghi cần đặt lại updated_at.
