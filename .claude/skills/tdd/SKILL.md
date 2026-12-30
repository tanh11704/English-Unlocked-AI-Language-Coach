---
name: tdd
description: Thực hiện một hành vi đã duyệt theo Red, Green, Refactor. Dùng cho tính năng, sửa lỗi và thay đổi hành vi AI.
argument-hint: EUALC-<số> AC-1
allowed-tools: Bash(mise exec -- ./gradlew :modules:*:test), Bash(mise exec -- ./gradlew :modules:*:test --tests *), Bash(mise exec -- ./gradlew :app:test), Bash(mise exec -- ./gradlew :app:test --tests *), Bash(mise exec -- ./gradlew :platform:test), Bash(mise exec -- ./gradlew :platform:test --tests *), Bash(mise exec -- ./gradlew aiEval), Bash(mise exec -- pnpm --dir apps/web lint), Bash(mise exec -- pnpm --dir apps/web exec tsc --noEmit), Bash(mise exec -- pnpm --dir apps/web test), Bash(make gen-openapi), Bash(make gen-web), Bash(make shell-lint), Bash(make check-ci), Bash(git diff --stat)
---
Dùng $ARGUMENTS để xác định story và AC. Kiểm tra kế hoạch đã duyệt có nhận xét thật từ english-teacher. Nếu thiếu, quay lại quy trình lập kế hoạch trong [skill story](../story/SKILL.md). Không tự coi kế hoạch là đã duyệt.

Làm một hành vi mỗi vòng. Chạy test liên quan trước khi sửa để phân biệt lỗi có sẵn. Với lỗi sản phẩm, tái hiện bằng regression test. Với API (code-first SpringDoc 3.x), sau test Red hãy thêm/sửa controller và DTO kèm annotation SpringDoc theo §3, chạy `make gen-openapi` để xuất `api/API_SPEC.yaml` rồi chạy `make gen-web` để tái sinh client Orval (iOS tự sinh qua `swift-openapi-generator`). Với script shell (`*.sh`), chạy `make shell-lint`.

1. **Red** — Viết test nhỏ nhất thể hiện AC. Chạy riêng test, ghi lệnh, tên test, kỳ vọng và kết quả thực tế. Nếu xanh ngay, kiểm tra lại giả định và phạm vi bao phủ. Lỗi môi trường, không tìm thấy test, biên dịch hoặc thiếu runner không chứng minh hành vi sai. Nếu thiếu runner, báo vướng mắc. Khi đỏ đúng lý do, dừng chờ người dùng duyệt trước khi viết logic.
2. **Green** — Sau duyệt, viết lượng code tối thiểu để đạt hành vi. Chạy lại đúng test bằng cùng lệnh. Không nới assertion, đổi fixture để che lỗi hay bỏ test.
3. **Refactor** — Khi xanh, cải thiện cấu trúc nếu cần. Chạy lại test mục tiêu và bộ hồi quy liên quan. Nếu đỏ, xử lý trước khi sang AC tiếp. Không gộp hành vi mới vào bước này.

Ghi trong hội thoại để /verify sử dụng. Mỗi dòng gồm AC, tên test, lệnh, lỗi Red thực tế, kết quả Green, thay đổi Refactor và regression. Phân biệt kiểm tra tự động với nhận xét sư phạm. Không dùng Stop hook, test bị skip hay kết quả chưa chạy làm bằng chứng.

## Phạm vi phê duyệt và vòng lặp
- Khi kế hoạch ghi rõ người dùng chọn duyệt nhóm, chạy tất cả test Red trong nhóm trước khi viết logic. Trình bằng chứng từng AC trong một lần duyệt. Chỉ áp dụng cho danh sách đã duyệt. Nếu test chưa đúng, sửa và chạy lại. Nếu sai AC, quay về [planning](../story/SKILL.md) cùng english-teacher.
- Sau Refactor và kiểm tra cục bộ, chuyển sang Red của AC hoặc nhóm kế tiếp. Khi hết AC, chạy hồi quy toàn phạm vi. Nếu lỗi do tái cấu trúc, quay lại Refactor. Nếu sai hành vi, quay về Green với test đã duyệt hoặc Red nếu cần test mới. Chạy lại hồi quy trước /verify.
