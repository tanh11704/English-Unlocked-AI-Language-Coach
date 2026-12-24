import Foundation

@testable import EnglishUnlocked

/// Dấu cài đặt trong UserDefaults, chỉ để test logic xóa token của lần cài trước. App dùng FileInstallMarker
/// (N5, /verify EUALC-123 lần 6): để trong target test thì không ai nối lại được vào AppEnvironment.
struct UserDefaultsInstallMarker: InstallMarker, @unchecked Sendable {
  let defaults: UserDefaults
  let key: String

  var isSet: Bool { defaults.bool(forKey: key) }
  func set() throws { defaults.set(true, forKey: key) }
}

extension FreshInstallTokenReset {
  static let key = "auth.didLaunchBefore"

  init(defaults: UserDefaults, store: TokenStore) {
    self.init(marker: UserDefaultsInstallMarker(defaults: defaults, key: Self.key), store: store)
  }
}

extension FreshInstallGuardedTokenStore {
  convenience init(
    defaults: UserDefaults, store: TokenStore,
    isProtectedDataAvailable: @escaping @Sendable () -> Bool
  ) {
    self.init(
      marker: UserDefaultsInstallMarker(defaults: defaults, key: FreshInstallTokenReset.key),
      store: store, isProtectedDataAvailable: isProtectedDataAvailable)
  }
}
