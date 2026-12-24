import SwiftUI

/// Băng nhắc bản Debug dùng tài khoản thử. Không có trong bản Release.
struct DebugBanner: View {
  var body: some View {
    #if DEBUG
      Text("debug.banner")
        .font(DesignTokens.Typography.caption)
        .foregroundStyle(DesignTokens.Color.primaryForeground)
        .padding(.horizontal, DesignTokens.Spacing.md)
        .padding(.vertical, DesignTokens.Spacing.xs)
        .frame(maxWidth: .infinity)
        .background(DesignTokens.Color.primary)
        .accessibilityAddTraits(.isStaticText)
    #endif
  }
}
