# SwiftUI
Trong apps/ios/EnglishUnlocked chạy `xcodebuild -list -project EnglishUnlocked.xcodeproj`. Xác nhận scheme và chọn simulator bằng -showdestinations. Chạy `xcodebuild -project EnglishUnlocked.xcodeproj -scheme EnglishUnlocked -destination 'platform=iOS Simulator,id=<UUID>' build` rồi thay build bằng test nếu đã có test target. Nếu thiếu project.pbxproj hoặc target, báo rõ và ghi kịch bản kiểm thử thủ công.

Xem ContentView.swift và EnglishUnlockedApp.swift. Dùng async/await, cập nhật UI trên MainActor, dùng client sinh từ openapi.yaml đồng bộ với api/API_SPEC.yaml. Không chép URL localhost vào tính năng mới. Đọc UI/UX, Learning Methodology trên ENGLISH và ../../.claude/skills/learning-ux/SKILL.md. Thử Dynamic Type, VoiceOver, từ chối mic và mất mạng.
