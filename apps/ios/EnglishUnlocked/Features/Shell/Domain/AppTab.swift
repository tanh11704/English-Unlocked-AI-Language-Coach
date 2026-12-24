import Foundation

/// Năm tab giống web (EUALC-23): Trang chủ · Học · Luyện AI · Tiến độ · Cá nhân.
enum AppTab: String, CaseIterable, Identifiable {
  case home, learn, ai, progress, profile

  var id: String { rawValue }
  var titleKey: String { "nav.\(rawValue)" }

  var systemImage: String {
    switch self {
    case .home: "house"
    case .learn: "book"
    case .ai: "bubble.left.and.text.bubble.right"
    case .progress: "chart.line.uptrend.xyaxis"
    case .profile: "person.crop.circle"
    }
  }
}
