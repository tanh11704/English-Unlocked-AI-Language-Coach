# EUALC-137 · Vòng đời phiên đăng nhập

[AC3](https://tanh11704.atlassian.net/browse/EUALC-137) tiếp nối [đăng nhập EUALC-24](EUALC-24.md). Xem [OpenAPI](../../api/API_SPEC.yaml) và [Identity](../../backend/modules/identity/README.md).

## Làm mới phiên

Gửi `POST /api/v1/auth/refresh` với trường JSON `refreshToken`. Không cần access token. Khi nhận 200, client thay cả hai token. JWT mới giữ nguyên `sub` và `sid`, hiệu lực 900 giây. Refresh token mới có hạn 30 ngày kể từ lúc đổi. Chỉ SHA-256 của refresh token được lưu.

Client cần dùng chung một yêu cầu làm mới cho các request đồng thời. Nếu hai yêu cầu cùng dùng một token, chỉ một yêu cầu nhận cặp mới. Yêu cầu thua không được ghi đè kết quả thành công.

Token không tồn tại, hết hạn, bị thu hồi, đã đổi hoặc tài khoản chưa xác thực hoặc không còn ACTIVE đều trả 401 `UNAUTHENTICATED`. Áp dụng quyết định của PO cho mâu thuẫn giữa gợi ý thu hồi ngay trong Jira và [Database Design](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131106).

- Trong 60 giây đầu sau khi đổi, dùng lại token cũ bị từ chối và giữ nguyên token kế tiếp.
- Từ giây 60, dùng lại token cũ thu hồi toàn bộ family với lý do `REUSE`. Các phiên độc lập vẫn hoạt động.

Trong cùng transaction, khóa dòng tài khoản trước khi đọc lại token. Khi đổi, chèn token kế tiếp và cập nhật có điều kiện `rotated_at`, `replaced_by` trên dòng cũ. Nếu cập nhật thất bại, rollback cả hai thao tác. Khi phát hiện reuse, commit thu hồi trước khi controller trả 401. JWT đã phát hành vẫn có hiệu lực đến khi hết hạn, tối đa 15 phút.

## Đăng xuất

- `POST /api/v1/auth/logout` nhận trường JSON `refreshToken`. Gọi không kèm JWT để dùng được cả khi access token đã hết hạn. Backend thu hồi toàn bộ family với lý do `LOGOUT`, kể cả token kế tiếp đã cấp do một yêu cầu refresh đồng thời. Gọi lại hoặc gửi token không tồn tại vẫn nhận 204.
- `POST /api/v1/auth/logout-all` cần Bearer JWT hợp lệ. Backend lấy chủ tài khoản từ `sub`, thu hồi mọi refresh token của tài khoản đó với lý do `LOGOUT_ALL` và trả 204. Thiếu hoặc sai JWT trả 401 `UNAUTHENTICATED`.
- Cả hai thao tác đồng bộ với refresh bằng khóa dòng tài khoản. Các token đã thu hồi giữ nguyên lý do ban đầu. Client cần xóa thông tin phiên cục bộ sau khi đăng xuất. JWT đã cấp vẫn có thể dùng đến khi hết hạn.

## Kiểm thử

`LogoutIT` kiểm tra đăng xuất từng phiên, đăng xuất lặp sau xoay vòng, giới hạn theo chủ JWT, yêu cầu xác thực và đăng xuất mọi thiết bị đồng thời với refresh.


`RefreshDecisionTest` kiểm tra biên thời gian. `RefreshSessionIT` chạy MockMvc với PostgreSQL Testcontainers, kiểm tra JWT bằng `/me`, liên kết giữa hai token, hạn trượt, thu hồi và hai yêu cầu song song. Việc giữ câu trả lời chưa lưu khi đang học phụ thuộc client.
