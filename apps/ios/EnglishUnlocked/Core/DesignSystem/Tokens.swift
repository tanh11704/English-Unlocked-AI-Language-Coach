// Sinh từ packages/design-tokens/tokens.json bằng `node packages/design-tokens/build-swift.mjs`. Không sửa tay.
import SwiftUI

enum DesignTokens {
  enum Color {
    static let background = SwiftUI.Color(light: 0xf8fafc, dark: 0x0f172a)
    static let surface = SwiftUI.Color(light: 0xffffff, dark: 0x1e293b)
    static let foreground = SwiftUI.Color(light: 0x0f172a, dark: 0xf1f5f9)
    static let mutedForeground = SwiftUI.Color(light: 0x475569, dark: 0xa3b1c6)
    static let primary = SwiftUI.Color(light: 0x4338ca, dark: 0xa5b4fc)
    static let primaryForeground = SwiftUI.Color(light: 0xffffff, dark: 0x1e1b4b)
    static let border = SwiftUI.Color(light: 0xcbd5e1, dark: 0x334155)
    static let inputBorder = SwiftUI.Color(light: 0x64748b, dark: 0x94a3b8)
    static let ring = SwiftUI.Color(light: 0x4338ca, dark: 0xa5b4fc)
  }

  enum Spacing {
    static let xs: CGFloat = 4
    static let sm: CGFloat = 8
    static let md: CGFloat = 16
    static let lg: CGFloat = 24
    static let xl: CGFloat = 32
  }

  enum Typography {
    static let title = SwiftUI.Font.system(.title2, weight: .bold)
    static let headline = SwiftUI.Font.system(.headline, weight: .semibold)
    static let body = SwiftUI.Font.system(.body, weight: .regular)
    static let callout = SwiftUI.Font.system(.callout, weight: .regular)
    static let caption = SwiftUI.Font.system(.footnote, weight: .regular)
  }
}
