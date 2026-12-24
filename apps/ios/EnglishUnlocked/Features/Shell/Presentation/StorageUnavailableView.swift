import SwiftUI

/// Keychain chưa đọc được: máy vừa khởi động lại chưa mở khóa, cài lại app chưa xóa được token cũ, hoặc lỗi khác.
/// Không biết người học còn đăng nhập hay không, nên câu chữ không hứa điều đó.
/// AppState tự thử lại khi máy được mở khóa hoặc app quay lại foreground; nút Thử lại để người học chủ động.
struct StorageUnavailableView: View {
  let retry: () -> Void
  let retryFailed: Bool
  let retryFailureVersion: Int

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: DesignTokens.Spacing.md) {
        Text("auth.storageUnavailableTitle")
          .font(DesignTokens.Typography.title)
          .foregroundStyle(DesignTokens.Color.foreground)
          .accessibilityAddTraits(.isHeader)
        Text("auth.storageUnavailableBody")
          .font(DesignTokens.Typography.body)
          .foregroundStyle(DesignTokens.Color.foreground)
          .fixedSize(horizontal: false, vertical: true)
        Button(action: retry) {
          Text("auth.retry")
            .font(DesignTokens.Typography.headline)
            .frame(maxWidth: .infinity, minHeight: 44)
        }
        .buttonStyle(.borderedProminent)
        if retryFailed {
          Text("auth.retryFailed")
            .font(DesignTokens.Typography.body)
            .foregroundStyle(DesignTokens.Color.foreground)
            .fixedSize(horizontal: false, vertical: true)
        }
      }
      .frame(maxWidth: .infinity, alignment: .leading)
      .padding(DesignTokens.Spacing.lg)
    }
    .background(DesignTokens.Color.background)
    .onChange(of: retryFailureVersion) {
      // Text giống hệt lần trước thì VoiceOver không tự đọc lại, nên announce mỗi lần chạm vẫn lỗi.
      AccessibilityNotification.Announcement(LocalizedKey("auth.retryFailed").text).post()
    }
  }
}
