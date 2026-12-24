import Foundation

/// Đánh dấu app đã mở ít nhất một lần trên lần cài này. Mất khi gỡ app. App dùng FileInstallMarker.
protocol InstallMarker: Sendable {
  var isSet: Bool { get }
  func set() throws
}

/// Keychain còn giữ token sau khi gỡ app. Lần mở đầu tiên sau khi cài thì xóa token cũ.
struct FreshInstallTokenReset {
  let marker: InstallMarker
  let store: TokenStore

  /// Trả về true khi token của lần cài trước đã chắc chắn được xóa (hoặc đã xóa ở lần mở trước).
  /// Xóa hoặc ghi dấu thất bại (Keychain chưa sẵn sàng) thì trả false, để lần sau thử lại.
  @discardableResult
  func run() -> Bool {
    guard !marker.isSet else { return true }
    guard (try? store.clear()) != nil, (try? marker.set()) != nil else { return false }
    return true
  }
}
