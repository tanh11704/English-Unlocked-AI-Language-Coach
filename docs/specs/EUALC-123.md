# EUALC-123 · iOS shell (SwiftUI)

[Task](https://tanh11704.atlassian.net/browse/EUALC-123) thuộc Foundation & Platform. Task này làm song song với web shell [EUALC-23](EUALC-23.md) và dùng chung [OpenAPI](../../api/API_SPEC.yaml), [design tokens](../../packages/design-tokens/tokens.json) và microcopy. Xem thêm [quy ước iOS](../../apps/ios/AGENTS.md).

## Phạm vi

- **Cấu trúc:** `apps/ios/EnglishUnlocked` gồm `App/` (composition root, String Catalog), `Core/` (Config, DesignSystem, SSE) và `Features/<feature>/{Domain,Data,Presentation}` cho Auth, Shell và MicCheck. Project dùng folder đồng bộ, nên file mới trong các thư mục này tự thuộc target, không cần sửa `project.xcproj`.
- **Tab:** 5 tab giống web (Trang chủ · Học · Luyện AI · Tiến độ · Cá nhân). Mỗi tab có icon và nhãn. Trang tạm không có số liệu giả. Tab Cá nhân có Thử micro và Đăng xuất.
- **Design tokens:** `packages/design-tokens/tokens.json` có thêm `spacing` (point) và `typography` (text style của Dynamic Type). Chạy `node packages/design-tokens/build-swift.mjs` để sinh `Core/DesignSystem/Tokens.swift`, không sửa tay file này. CSS của web chỉ đọc `light`/`dark` nên không bị ảnh hưởng.
- **Client OpenAPI:** swift-openapi-generator sinh client lúc build từ `openapi.yaml` (symlink tới `api/API_SPEC.yaml`). `RemoteAuthRepository` gọi `login` bằng async/await.
- **Đăng nhập email:**
  - Token lưu trong Keychain (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`) và không được log.
  - `AuthSession` gắn access token vào request. Gặp 401 thì xoay vòng refresh token, các lần 401 đồng thời chỉ refresh một lần và cùng nhận một kết quả.
  - Chỉ khi backend từ chối refresh token thì mới xóa token và về màn đăng nhập kèm "Phiên đăng nhập đã hết hạn…". Mất mạng, lỗi server hay lỗi không rõ khi refresh thì giữ phiên và báo lỗi. Request đến muộn sau khi phiên đã hết không refresh lại bằng token cũ.
  - Phân biệt ba trạng thái khi mở app: có token (vào app), không có token (màn đăng nhập), không đọc được Keychain, ví dụ máy vừa khởi động lại và chưa mở khóa lần đầu. Ở trạng thái thứ ba, app không xóa gì, hiện "Mở khóa máy để tiếp tục" kèm nút Thử lại, và tự thử lại khi máy được mở khóa hoặc app quay lại foreground. Câu chữ trung tính thiết bị (app chạy cả iPad) và không hứa "vẫn đang đăng nhập", vì màn này cũng hiện khi cài lại app mà chưa xóa được token cũ.
  - Người học chạm Thử lại mà vẫn lỗi thì hiện "Vẫn chưa được. Hãy kiểm tra máy đã mở khóa…" dưới nút, VoiceOver đọc mỗi lần. Lần thử tự động lỗi thì không hiện. Rời màn này thì dòng đó mất.
  - Keychain đọc được nhưng dữ liệu hỏng (không giải mã được) thì xóa mục đó và về màn đăng nhập. Xóa lỗi thì ở lại trạng thái không đọc được Keychain. Keychain đang khóa (`errSecInteractionNotAllowed`) hay mọi mã lỗi khác thì **không bao giờ** xóa.
  - Đăng xuất mà xóa token thất bại thì vẫn đăng nhập và hiện "Chưa đăng xuất được. Bạn vẫn đang đăng nhập…" (VoiceOver đọc mỗi lần thất bại). Chạm Đăng xuất để thử lại.
  - Refresh bị từ chối chỉ xóa đúng cặp token vừa bị từ chối. Nếu người học đã đăng nhập lại trong lúc đó thì giữ phiên mới. Nhiều request cùng gặp 401 sau refresh chỉ báo hết phiên một lần. Lỗi Keychain trả `AuthError.storage`, không coi là hết phiên.
  - Lần mở đầu tiên sau khi cài app sẽ xóa token còn sót trong Keychain, vì iOS giữ Keychain sau khi gỡ app. `FreshInstallGuardedTokenStore` bọc Keychain: chưa xóa xong token của lần cài trước thì mọi lần đọc/ghi đều báo lỗi (app hiện màn "Mở khóa máy"), không bao giờ dùng token cũ. Dấu "đã mở trên lần cài này" là file `Application Support/auth.didLaunchBefore` (`FileInstallMarker`), không dùng `UserDefaults`: mở app trước lần mở khóa đầu, `UserDefaults` có thể giữ bản rỗng đã đọc lúc đó và làm app xóa nhầm token hợp lệ sau khi mở khóa. App chỉ hỏi file có tồn tại không, đọc thẳng từ đĩa mỗi lần; đây là metadata nên đọc được cả trước lần mở khóa đầu. File ghi với `FileProtectionType.none` chỉ để phòng hờ. **Không đổi tên hay vị trí file này**: đổi thì mọi người dùng bị coi là cài mới và bị đăng xuất (có test khóa tên file). Lúc protected data chưa sẵn sàng thì vẫn không xóa gì. Kiểm dấu, xóa và đặt dấu nằm trong cùng một lock. Bản Debug và Release dùng hai mục Keychain riêng.
  - **Bản Debug dùng `FakeAuthRepository`** (`an@example.com` / `mat-khau-dung`, giống stub web) và hiện băng "Bản Debug · tài khoản thử". Bản Release không chứa auth giả. CI kiểm bằng `.github/scripts/check-no-fake-auth.sh`:
    - Đối chứng: bắt buộc tìm thấy chuỗi `EUALC123-DEBUG-FAKE-AUTH-MARKER` (có trong mọi token giả) trong bản Debug.
    - Quét mọi file Mach-O của bản Release (build như bản archive, đã strip) bằng `grep -aqF` dưới `LC_ALL=C`, không dùng pipeline. Thiếu file hoặc grep lỗi đọc thì fail.
  - **Chưa có endpoint refresh** (EUALC-137). Ở bản Release, `RemoteAuthRepository.refresh` báo hết phiên, nên phiên kết thúc khi access token hết hạn, giống web. Đăng xuất hiện chỉ xóa token trên máy.
- **Base URL:** lấy từ build setting `API_BASE_URL` qua khóa `EUAPIBaseURL` trong `Info.plist`, mặc định để trống. Nếu trống, bản Release báo lỗi kết nối khi đăng nhập. Không chép URL localhost vào code.
- **SSE:** `SSEClient.events(for:session:)` đọc `URLSession.bytes`, còn `SSEParser` tách event theo WHATWG. API hiện chưa có endpoint SSE, nên phần này mới chỉ test bằng luồng giả.
- **i18n:**
  - `App/Localizable.xcstrings` và `App/InfoPlist.xcstrings` có ngôn ngữ nguồn `vi`, kèm bản `en`. App theo ngôn ngữ riêng của app trong Cài đặt iOS. Máy dùng ngôn ngữ khác VI/EN sẽ hiện tiếng Việt.
  - Bản tiếng Anh theo chính tả và từ ngữ Mỹ (practice, cellular data), áp dụng cả `apps/web/messages/en.json` vì hai nền tảng dùng chung chuỗi.
  - Catalog sinh bằng `python3 apps/ios/scripts/strings.py`. Chuỗi trùng web lấy từ `apps/web/messages`, chuỗi riêng iOS nằm trong `IOS_ONLY`.
- **Thử micro:**
  - Xin quyền, ghi tối đa 15 giây, nghe lại, xóa. Đang đeo tai nghe có dây hoặc Bluetooth/AirPods thì nghe lại qua tai nghe; không đeo thì ra loa ngoài, kể cả khi bật gạt im lặng.
  - Bản ghi là file `.m4a` trong thư mục tạm, không upload, không log. Mỗi lần mở màn Thử micro, app dọn file `mic-check-*.m4a` còn sót, ví dụ khi app bị tắt lúc đang ghi.
  - Rời màn hình, chuyển tab, đưa app xuống nền hoặc khóa máy đều dừng ghi, tắt micro và xóa bản ghi.
  - Đang ghi mà bị cắt ngang thì bỏ phần đã ghi. Có hai thông báo riêng: cuộc gọi, Siri hoặc báo thức hiện "Bản ghi đã dừng vì máy cần dùng âm thanh…", còn rút tai nghe hoặc AirPods mất kết nối hiện "Bản ghi đã dừng vì micro hoặc tai nghe vừa bị ngắt…". Chỉ mất thiết bị phát (ví dụ tắt loa Bluetooth) mà micro vẫn còn thì vẫn ghi tiếp.
  - Đang nghe lại mà bị cắt ngang, rút tai nghe hoặc AirPods mất kết nối thì dừng phát, không chuyển ra loa ngoài. Bản ghi vẫn còn, nút Nghe lại bấm được ngay, màn hình hiện và VoiceOver đọc "Đã dừng phát. Bản ghi vẫn còn…".
  - `AVAudioPlayer` không tự dừng khi mất tai nghe mà chuyển ra loa ngoài. Vì vậy app pause ngay trên thread hệ thống post `routeChangeNotification` (lý do `oldDeviceUnavailable`), rồi mới dừng hẳn và cập nhật UI trên main. Mọi lời gọi vào player đi qua một lock. Cách này giảm độ trễ nhưng **không bảo đảm 0 ms** tiếng lọt ra loa; phải quay video trên máy thật.
  - Câu mẫu nằm trong `MicCheckContent`, không đặt trong String Catalog. VoiceOver đọc "Hello, my name is" bằng giọng tiếng Anh Mỹ (`en-US`) và không đọc dấu "…". Câu gợi ý điền tên có nhãn đọc riêng: "Đọc tên của bạn ở cuối câu.".
  - Xóa bản ghi không hỏi lại.
- **Deployment target:** iOS 26.0, để chạy được trên iPhone iOS 26 và simulator 27.

## Kiểm thử tự động

- Cần **Xcode 27** trở lên vì `project.xcproj` dùng định dạng project mới của Xcode 27. Nếu chưa đặt `DEVELOPER_DIR`, `ios-ci.sh` gọi `.github/scripts/select_xcode.py` để chọn bản Xcode ổn định mới nhất trong `/Applications`: bỏ bản có "beta", "RC" hay "Release Candidate"/"Release-Candidate" trong tên thư mục, tên đích symlink hoặc thư mục chứa đích đó (không phân biệt hoa thường), so phiên bản dạng số. Không dựa vào số build, vì bản chính thức cũng có thể kết thúc bằng chữ thường (Xcode 15.0 là `15A240d`). Tự chọn bằng `DEVELOPER_DIR=/Applications/<Xcode 27>.app/Contents/Developer`.
- Từ root: `.github/scripts/ios-ci.sh` chạy XCTest trên simulator, build bản Release và kiểm bản Release không có auth giả. Simulator do `.github/scripts/select_simulator.py` chọn: iPhone trên runtime iOS mới nhất nhưng không mới hơn SDK của Xcode đang dùng; không có thì báo rõ. Đặt `SIMULATOR_ID=<UUID>` để chọn máy.
- `xcode-select -p` trỏ tới CommandLineTools thì test vẫn chạy nhờ `DEVELOPER_DIR`, nhưng khi có test fail, `xcodebuild` báo `unable to find utility "simctl"` lúc thu thập chẩn đoán (nó gọi simctl theo `xcode-select`). Không ảnh hưởng kết quả; sửa bằng `sudo xcode-select -s /Applications/Xcode.app`.
- Chạy riêng từng lớp test: `xcodebuild test -project apps/ios/EnglishUnlocked/EnglishUnlocked.xcodeproj -scheme EnglishUnlocked -destination 'platform=iOS Simulator,id=<UUID>' -only-testing:EnglishUnlockedTests/<Class>`.
- Token: `node --test packages/design-tokens/build-swift.test.mjs`. Catalog: `python3 apps/ios/scripts/strings.py --check`. Workflow: `python3 -m unittest discover -s tests/ci -v`.
- CI chạy `.github/workflows/ios.yml` trên runner `xcode-27` của GitHub (arm64, macOS 27) khi đổi `apps/ios/**`, API, token, `apps/web/messages/**`, workflow hoặc script CI. Bước đầu in bản Xcode được chọn và runtime simulator có trên image. Không có bản Xcode ổn định thì dừng với `::error::`. Khác bản trên máy phát triển (Xcode 27.3, build 27C47, khai báo trong `env` của bước) thì chỉ `::warning::`, không fail. Không skip build/test: CI phải xanh trước khi merge.

## Chưa kiểm chứng

- **Xoay vòng refresh token** mới có unit test. App chưa có chỗ nào gọi `AuthSession`, và API chưa có endpoint refresh (EUALC-137).
- **SSE** chưa thử với server thật vì API chưa có endpoint SSE. Mới test bằng luồng giả.
- **Thử micro** chưa thử trên máy thật. Hành vi audio thật (ngắt, đổi route, Bluetooth, gạt im lặng) chỉ kiểm được bằng checklist dưới đây.
- **Rút tai nghe khi đang nghe lại:** app pause ngay để giảm độ trễ nhưng **không bảo đảm 0 ms** tiếng lọt ra loa ngoài. Cần video có tiếng trên máy thật.
- **Cài lại app rồi mở khi máy chưa mở khóa** (và mở app trước lần mở khóa đầu sau khi khởi động lại máy): mới có unit test với Keychain giả lập; chưa thử trên máy thật.

## Thử trên iPhone thật

Ghi đạt hoặc lỗi kèm ảnh chụp hay quay màn hình vào PR. Trước khi có kết quả, các mục này là "chưa kiểm chứng".

- [ ] Mở `apps/ios/EnglishUnlocked/EnglishUnlocked.xcodeproj` trong Xcode, chọn iPhone thật rồi chạy scheme EnglishUnlocked (Debug).
- [ ] Màn đăng nhập có băng "Bản Debug · tài khoản thử". Sai mật khẩu thì thấy "Email hoặc mật khẩu chưa đúng…" và email vẫn còn trong ô. Đúng `an@example.com` / `mat-khau-dung` thì vào Trang chủ.
- [ ] Bật VoiceOver, sai mật khẩu hai lần liên tiếp: lần nào VoiceOver cũng đọc thông báo lỗi. Nút con mắt được đọc là "Hiện mật khẩu", không phải "Mật khẩu".
- [ ] Bật chế độ máy bay rồi đăng nhập: thấy "Bạn đang offline…". Tắt máy bay, đăng nhập lại được.
- [ ] Tắt hẳn app rồi mở lại: vẫn đăng nhập (token nằm trong Keychain). Cá nhân → Đăng xuất: về màn đăng nhập.
- [ ] Đăng nhập, gỡ app rồi cài lại: phải đăng nhập lại, không tự vào Trang chủ bằng token cũ trong Keychain.
- [ ] Tắt hẳn app, khởi động lại iPhone, chưa mở khóa mà mở app (ví dụ từ thông báo) hoặc chờ app được prewarm: không bị đưa về màn đăng nhập. Nếu thấy "Mở khóa máy để tiếp tục" thì chạm Thử lại khi máy vẫn khóa: thấy và VoiceOver đọc "Vẫn chưa được…". Mở khóa: app tự vào Trang chủ. VoiceOver đọc tiêu đề rồi đến đoạn giải thích.
- [ ] Đăng nhập, gỡ app, cài lại, khởi động lại máy rồi mở app trước khi mở khóa (nếu làm được): sau khi mở khóa phải về màn đăng nhập, không vào Trang chủ bằng token của lần cài trước.
- [ ] Trên iPad (nếu có): màn "Mở khóa máy" và màn Thử micro (hộp thoại xin quyền, ghi bị cắt ngang, rút tai nghe) không nhắc iPhone hay phone, ở cả VI và EN.
- [ ] Hộp thoại xin quyền micro: nút của hệ thống có đúng là "Cho phép"/"Allow" như câu `micCheck.requesting` không, kể cả khi máy để ngôn ngữ khác VI/EN.
- [ ] Khởi động lại máy, mở app trước khi mở khóa (ví dụ qua thông báo hoặc VoiceOver), rồi mở khóa: **vẫn đăng nhập, không bị đăng xuất**. Đây là điều cần kiểm chính. Phụ: file `auth.didLaunchBefore` có thuộc tính `NSFileProtectionNone` (simulator không hỗ trợ data protection nên không kiểm được tự động).
- [ ] Khôi phục bản sao lưu (iCloud hoặc Finder) sang **máy khác**: app về màn đăng nhập, không lỗi, không kẹt ở "Mở khóa máy". Lý do: file dấu nằm trong Application Support nên đi theo bản sao lưu, còn token lưu Keychain loại `AfterFirstUnlockThisDeviceOnly` (`KeychainTokenStore.swift`, hàm `save`) nên không chuyển sang máy mới. Khôi phục về cùng máy thì cả hai cùng quay lại, vẫn đăng nhập.
- [ ] VoiceOver: vuốt qua tab bar nghe đủ 5 nhãn. Ghi lại cách giọng tiếng Việt đọc "Luyện AI" (câu hỏi mở của english-teacher).
- [ ] Cỡ chữ AX3: không bị cắt chữ, nút ghi vẫn bấm được. Nhấn giữ tab bar thì hiện nhãn (Large Content Viewer).
- [ ] **Thử micro:** chạm Cho phép micro → hộp thoại iOS → Cho phép → Bắt đầu ghi → đọc "Hello, my name is …" → Dừng → Nghe lại (không đeo tai nghe: bật gạt im lặng vẫn nghe qua loa ngoài) → Xóa → thấy "Đã xóa bản ghi.".
- [ ] Ghi đến `0:15` thì tự dừng và thấy "Đã ghi đủ 15 giây…".
- [ ] Đang ghi thì có cuộc gọi đến, báo thức hoặc Siri: ghi dừng, thấy "Bản ghi đã dừng vì máy cần dùng âm thanh…", không báo đủ 15 giây, không còn nút Nghe lại.
- [ ] Đeo AirPods rồi chạm Nghe lại: nghe trong AirPods, loa ngoài im lặng. Lặp lại với tai nghe có dây.
- [ ] Đang nghe lại bằng AirPods thì cất AirPods vào hộp, hoặc rút tai nghe có dây: tiếng dừng, **không** chuyển ra loa ngoài, thấy và VoiceOver đọc "Đã dừng phát. Bản ghi vẫn còn…". Chạm Nghe lại thì nghe từ đầu. **Quay video** có tiếng (bằng máy khác, đặt gần loa iPhone) cho cả tai nghe có dây và AirPods, ghi lại có nghe tiếng lọt ra loa hay không.
- [ ] Đang nghe lại thì có báo thức hoặc Siri: tiếng dừng, thấy cùng thông báo, nút Nghe lại bấm được ngay.
- [ ] Đang ghi bằng tai nghe thì rút tai nghe có dây, hoặc cất AirPods vào hộp: thấy "…micro hoặc tai nghe vừa bị ngắt…", không phải câu về cuộc gọi. Chạm Ghi lại thì ghi được bằng micro của máy.
- [ ] VoiceOver ở giao diện VI và EN: câu mẫu được đọc là "Hello, my name is" bằng giọng tiếng Anh Mỹ, không nghe "chấm chấm chấm" hay "ellipsis". Câu gợi ý được đọc là "Đọc tên của bạn ở cuối câu.". Nếu máy chưa tải giọng tiếng Anh nâng cao, ghi lại máy đọc thế nào.
- [ ] Đang ghi thì chuyển tab hoặc về màn hình chính: chấm cam micro của iOS tắt, quay lại thì không còn bản ghi.
- [ ] Từ chối quyền micro: thấy "Micro đang tắt" và nút Mở Cài đặt. Bật lại quyền trong Cài đặt rồi quay về app: sẵn sàng ghi (hoặc chạm Thử lại).
- [ ] Cài đặt → English Unlocked → Ngôn ngữ → English: không còn chuỗi tiếng Việt sót lại, câu mẫu vẫn là tiếng Anh.
- [ ] Người dạy cùng người học A0 làm theo [Thử với người học A0](#thử-với-người-học-a0).

## Thử với người học A0

Tiêu chí của english-teacher. Người dạy ghi đạt hoặc lỗi kèm ảnh chụp hay ghi màn hình cho từng mục. Ngưỡng đạt (bao nhiêu người hiểu đúng) chưa có trong AC, cần người dùng quyết định.

1. **Tự hoàn thành:** người học tự đi hết đăng nhập → Thử micro → ghi → nghe lại → xóa trong khoảng 3 phút, không được hỏi. Ghi lại chỗ nào người học ngập ngừng.
2. **Nghe được bản ghi:** khi bật gạt im lặng, âm thanh phát ra loa ngoài và nghe rõ, không chỉ phát qua loa thoại. Nếu người học không nghe thấy gì, họ sẽ nghĩ micro hỏng.
3. **Diễn giải lại:** người học nói lại bằng lời của mình nghĩa của "Micro đang tắt", "Chưa dùng được micro" và câu riêng tư. Nếu hiểu sai, cần sửa microcopy.
4. **Lời hứa riêng tư khớp hành vi thật:** rời màn hình, chuyển tab, đưa app xuống nền hoặc tắt app rồi mở lại thì bản ghi không còn.
5. **Không phạt, không chấm:** không có chữ, màu hay icon nào ngụ ý giọng sai hay giọng chưa chuẩn.
6. **VoiceOver và cỡ chữ AX3:** đi hết luồng được. Đồng hồ ghi không đọc từng giây, chỉ thông báo lúc bắt đầu và lúc dừng.
7. **EN:** đổi sang tiếng Anh thì không còn chuỗi tiếng Việt sót lại, câu mẫu vẫn đúng.
8. **Chỉ báo Debug:** có trong bản Debug, không có trong bản Release.

Màn "Mở khóa máy" (3–5 người A0–A1, ít nhất một người dùng giao diện EN và một người dùng VoiceOver):

- Hỏi "Chuyện gì đang xảy ra? Bạn sẽ làm gì?": người học nói được "mở khóa máy" hoặc "chạm Thử lại", không ai nghĩ mình làm sai, mất tài khoản hay mất tiến độ.
- Cài lại app rồi về màn đăng nhập sau khi mở khóa: người học không thấy app đã nói sai với họ.
- Chạm Thử lại vẫn lỗi: người học hiểu đây là việc tạm thời và biết bước tiếp theo; VoiceOver đọc dòng phản hồi ngay sau khi chạm.
- Dynamic Type lớn nhất: tiêu đề xuống dòng vẫn đọc được, nút vẫn chạm được.
