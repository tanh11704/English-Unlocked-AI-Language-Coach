# EUALC-25 · Kiểm tra M0

[Milestone M0](https://tanh11704.atlassian.net/browse/EUALC-25) yêu cầu CI xanh và đăng nhập được từ iOS.

## CI

Đối chiếu SHA bằng `gh run list --commit "$(git rev-parse HEAD)"`. Kiểm tra các workflow áp dụng cho thay đổi. Chạy `.github/scripts/ios-ci.sh` từ root để kiểm XCTest, build Release và kiểm tra bản phát hành không chứa auth giả.

## Đăng nhập thật trên simulator

Theo [iOS shell](EUALC-123.md), Debug dùng tài khoản giả. Dùng Release với backend local và simulator riêng, sạch. Không dùng tài khoản cá nhân.

1. Khởi động PostgreSQL, Redis, Mailpit và backend theo [Identity](EUALC-24.md). Đặt `M0_URL` bằng địa chỉ gốc của backend trên 127.0.0.1, gồm giao thức và cổng, không thêm đường dẫn.
2. Trên database thử riêng, gọi `POST /api/v1/auth/registrations` với JSON `{"email":"m025@example.com","displayName":"Demo","password":"M025-demo-only!"}`. Dùng mã trong Mailpit để gọi `POST /api/v1/auth/registrations/{registrationId}/verification` theo [OpenAPI](../../api/API_SPEC.yaml). Không ghi token vào log.
3. Từ root, chọn simulator sạch bằng `SIMULATOR_ID` rồi chạy lệnh sau. Cờ `M0_SMOKE` chỉ bật test tích hợp khi có backend. `ENABLE_TESTABILITY` cho phép XCTest truy cập các kiểu nội bộ trong bản Release dùng để kiểm thử.

```bash
export DEVELOPER_DIR="$(python3 .github/scripts/select_xcode.py)"
cd apps/ios/EnglishUnlocked
xcodebuild test -project EnglishUnlocked.xcodeproj -scheme EnglishUnlocked \
  -configuration Release -destination "platform=iOS Simulator,id=${SIMULATOR_ID:?}" \
  -derivedDataPath "$PWD/build/M0DerivedData" -skipPackagePluginValidation \
  -only-testing:EnglishUnlockedTests/MilestoneLoginTests -parallel-testing-enabled NO \
  ONLY_ACTIVE_ARCH=YES ENABLE_TESTABILITY=YES CODE_SIGN_IDENTITY=- DEVELOPMENT_TEAM="" \
  API_BASE_URL="${M0_URL:?}" 'OTHER_SWIFT_FLAGS=$(inherited) -DM0_SMOKE' -jobs 2
```

Xác nhận có đúng một test chạy. Mật khẩu sai phải trả `invalidCredentials` và giữ trạng thái đăng xuất. Mật khẩu đúng phải chuyển sang `signedIn` và khởi tạo lại `AppEnvironment` vẫn đọc được phiên. Test đăng xuất khi kết thúc.

Kiểm tra giao diện riêng trên Release đã cấu hình cùng backend. Nhập sai mật khẩu rồi thử lại với mật khẩu đúng, kiểm tra Trang chủ, đóng và mở lại app trong thời hạn access token. Đăng xuất và kiểm tra màn đăng nhập. Không dùng kết quả khởi tạo lại môi trường làm bằng chứng đã thao tác UI.

## Bằng chứng ngày 25/12/2026

- Trên commit gốc `66ca854`, [Backend CI](https://github.com/tanh11704/English-Unlocked-AI-Language-Coach/actions/runs/51745800694) và [API compatibility](https://github.com/tanh11704/English-Unlocked-AI-Language-Coach/actions/runs/51745800796) đều đạt.
- Xcode 27.3, iPhone 18 Pro simulator iOS 27.2. Debug đạt 122 test. Sau khi khôi phục PostgreSQL và Redis, chạy lại bản Release đã biên dịch bằng lệnh trên với `test-without-building` thay cho `test`. Một test tích hợp đạt trong 0,814 giây. Lần trước timeout do Docker dừng.
- Không có Red về hành vi khi đủ dịch vụ. Không thay đổi logic ứng dụng. Chưa kiểm tra UI thủ công hay đóng và mở lại tiến trình.

## Kiểm tra giao diện ngày 26/12/2026

Trên iPhone 18 Pro simulator iOS 27.2, dùng XCUITest tạm ngoài repo với bản Release đã cài và backend local chạy từ `backend/app/build/libs/app.jar`. `Probe.testLogin` đạt 1/1, không có lỗi (136,078 giây).

- Nhập sai mật khẩu và bấm **Log in**. App hiển thị thông báo sai email hoặc mật khẩu.
- Mở lại app, nhập đúng tài khoản thử và bấm **Log in**. Thanh tab xuất hiện với **Home** được chọn.
- Gọi `terminate()`, xác nhận trạng thái `.notRunning`, rồi gọi `launch()`. App hiển thị **Home** và không còn ô đăng nhập. Đã đối chiếu ảnh màn hình sau khi mở lại.

Kết quả chỉ xác nhận khôi phục phiên khi access token còn hạn. Chưa kiểm tra đăng xuất qua UI hoặc phiên hết hạn.
