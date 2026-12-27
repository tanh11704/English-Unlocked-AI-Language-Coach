# EUALC-138 · Phiên đăng nhập trên web

[Story](https://tanh11704.atlassian.net/browse/EUALC-138) tiếp nối [web shell](EUALC-23.md), dùng [contract OpenAPI](../../api/API_SPEC.yaml) và [vòng đời phiên EUALC-137](EUALC-137.md). Phạm vi chỉ gồm web và BFF. Đăng xuất chỉ áp dụng cho phiên hiện tại.

## AC1 · Làm mới cookie

BFF kiểm tra Origin trước khi xử lý POST. Thiếu hoặc sai Origin trả 403 và giữ nguyên cookie. Proxy không chuyển tiếp trực tiếp các API cấp token.

1. `POST /bff/auth/refresh` lấy `eu_refresh` từ cookie, gửi JSON `{ refreshToken }` tới `POST /api/v1/auth/refresh` mà không kèm JWT.
2. BFF kiểm tra cặp token rồi trả 204 với hai cookie httpOnly, SameSite=Lax và Secure ở production. `eu_access` có Path=/ và Max-Age theo expiresIn. `eu_refresh` có Path=/bff/auth và hạn trượt 30 ngày.
3. Thiếu token hoặc backend từ chối phiên trả 401. Lỗi kết nối hoặc phản hồi token không hợp lệ trả 502. Cả hai trường hợp đều xóa cookie đúng Path và trả `application/problem+json`.

## AC2 · Giữ trang đang mở

Khi BFF trả 401, các request đang chờ trong cùng tab dùng chung kết quả refresh, kể cả 401 về muộn. Thành công thì gửi lại mỗi request đúng một lần. Thất bại thì trả 401 ban đầu cho màn hình. TanStack Query không tự thử lại 401. Trên trình duyệt hỗ trợ Web Locks, tab đến sau khi tab khác đang refresh sẽ đợi rồi kiểm tra phiên qua `/me`. Khi thiếu Web Locks, chỉ bảo đảm dùng chung trong một tab.

Middleware không nhận được cookie giới hạn ở /bff/auth khi mở trang. Nếu thiếu access cookie, middleware rewrite nội bộ yêu cầu HTML hoặc RSC sang bước khôi phục trong trang đăng nhập. Trình duyệt gọi POST cùng origin. Khi thành công, trình duyệt thay mục lịch sử bằng đường dẫn nội bộ đã kiểm tra qua `safeNext`, giữ path và query. Khi thất bại, trình duyệt về `/login?next=…`.

## AC3 · Đăng xuất

Nút Đăng xuất / Log out gọi `POST /bff/auth/logout`. BFF dùng refresh cookie để gọi `POST /api/v1/auth/logout` kể cả khi access token đã hết hạn. Backend thu hồi nhóm token của phiên này. Nếu không có refresh cookie, BFF vẫn xóa cookie cục bộ và trả 204. JWT đã cấp có thể còn hiệu lực tới khi hết hạn, tối đa 15 phút.

- Khi thành công, client xóa cache TanStack Query, gồm `["me"]`, rồi thay trang bằng `/login`. Các tab cùng origin nhận tín hiệu qua `BroadcastChannel` (dự phòng bằng sự kiện `storage`), xóa cache và quay về đăng nhập. Tín hiệu không chứa dữ liệu người học hay token. Khi trình duyệt lưu hồ sơ vào bộ nhớ Back/Forward, trang ẩn phần tên và tải lại khi được khôi phục.
- Nếu BFF không xác nhận được việc thu hồi, BFF xóa cookie và trả 502 kèm `X-EU-Session-Cleared: 1`. Client xóa cache và hiện cảnh báo trên trang đăng nhập. Nếu gateway trả 502 thiếu xác nhận này hoặc trình duyệt không gọi được BFF, nút cho phép thử lại vì chưa xác nhận được việc xóa cookie httpOnly.

## AC4 · Cá nhân

`useMe` gọi `GET /bff/api/v1/me` để hiện `displayName`. Trang giữ lựa chọn giao diện, ngôn ngữ và lối vào kiểm tra micro. Trạng thái tải, thông báo lỗi và các hành động dùng messages VI và EN.

- Nếu `/me` trả 401 và refresh thất bại (401 hoặc 502), hoặc request gửi lại vẫn trả 401, chọn **Đăng nhập lại / Log in again**. Sau đăng nhập, `safeNext` kiểm tra đường dẫn nội bộ để người học quay về trang Cá nhân với query ban đầu.
- Nếu `/me` trả 502 trực tiếp, chọn **Thử lại / Try again** để tải hồ sơ tại chỗ. Không gọi refresh cho lỗi này.

## AC5–6 · Kiểm tra

Chạy các lệnh trong [quy ước web](../../apps/web/AGENTS.md) từ thư mục gốc. Vitest kiểm tra Origin, allowlist, cookie, lỗi backend, 401 đồng thời, giao diện VI/EN và cache. Playwright dùng [backend giả](../../apps/web/e2e/stub-backend.mjs).

1. Trên màn hình 390 px và 1440 px, mở Cá nhân ở VI và EN. Giữ phản hồi /me để xem trạng thái tải, trả 502 rồi dùng Enter trên nút thử lại. Khi /me trả 200, kiểm tra tên và liên kết micro.
2. Đăng nhập, xóa riêng access cookie, mở `/profile?from=learn`. Kiểm tra URL, tên và hai cookie mới. Thử lại với JWT bị từ chối rồi với refresh cookie hết hạn.
3. Mở hồ sơ hai lần, đăng xuất bằng Enter, bấm Back. Kiểm tra không thấy tên cũ, cả hai cookie đã mất và BFF từ chối refresh cookie cũ.
4. Chặn POST logout một lần bằng phản hồi 502 từ gateway. Kiểm tra trang vẫn báo lỗi và cho đăng xuất lại. Mở hai tab, từ hồ sơ ở tab B chuyển sang Học, đăng xuất ở tab A rồi bấm Back tại tab B. Kiểm tra không còn tên người học cũ.
