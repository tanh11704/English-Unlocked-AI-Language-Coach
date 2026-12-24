import Foundation

/// TokenStore chỉ cho đọc hoặc ghi token sau khi token của lần cài trước đã được xóa.
///
/// Cài lại app rồi mở khi máy chưa mở khóa lần đầu thì chưa xóa được. Khi đó mọi thao tác ném lỗi để AppState
/// hiện màn "Mở khóa", không bao giờ dùng token cũ. Lúc protected data chưa sẵn sàng thì không xóa gì cả; mở khóa
/// xong mới đọc lại dấu cài đặt (app dùng FileInstallMarker, đọc được cả khi máy khóa).
final class FreshInstallGuardedTokenStore: TokenStore, @unchecked Sendable {
  struct ResetPending: Error {}

  private let reset: FreshInstallTokenReset
  private let isProtectedDataAvailable: @Sendable () -> Bool
  /// Bao trọn chuỗi kiểm tra cờ → xóa → đặt cờ, để hai lời gọi đồng thời không xóa token vừa lưu.
  private let lock = NSLock()

  init(
    marker: InstallMarker, store: TokenStore,
    isProtectedDataAvailable: @escaping @Sendable () -> Bool
  ) {
    reset = FreshInstallTokenReset(marker: marker, store: store)
    self.isProtectedDataAvailable = isProtectedDataAvailable
  }

  private func ensureReset() throws {
    try lock.withLock {
      if reset.marker.isSet { return }
      guard isProtectedDataAvailable(), reset.run() else { throw ResetPending() }
    }
  }

  func load() throws -> AuthTokens? {
    try ensureReset()
    return try reset.store.load()
  }

  func save(_ tokens: AuthTokens) throws {
    try ensureReset()
    try reset.store.save(tokens)
  }

  func clear() throws {
    try ensureReset()
    try reset.store.clear()
  }
}
