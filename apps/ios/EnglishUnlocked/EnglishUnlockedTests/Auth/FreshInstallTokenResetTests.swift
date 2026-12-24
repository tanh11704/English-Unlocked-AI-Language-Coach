import XCTest

@testable import EnglishUnlocked

/// S6 (/verify EUALC-123): Keychain còn token sau khi gỡ app; cài lại phải đăng nhập lại.
final class FreshInstallTokenResetTests: XCTestCase {
  private var suiteName: String!
  private var defaults: UserDefaults!
  private let tokens = AuthTokens(accessToken: "a", refreshToken: "r")

  override func setUp() {
    suiteName = "test.\(UUID().uuidString)"
    defaults = UserDefaults(suiteName: suiteName)
  }

  override func tearDown() {
    defaults.removePersistentDomain(forName: suiteName)
  }

  func test_firstLaunch_clearsLeftoverTokens() throws {
    let store = InMemoryTokenStore(tokens)
    FreshInstallTokenReset(defaults: defaults, store: store).run()
    XCTAssertNil(try store.load())
    XCTAssertTrue(defaults.bool(forKey: FreshInstallTokenReset.key))
  }

  func test_laterLaunch_keepsTokens() throws {
    let store = InMemoryTokenStore()
    FreshInstallTokenReset(defaults: defaults, store: store).run()
    try store.save(tokens)
    FreshInstallTokenReset(defaults: defaults, store: store).run()
    XCTAssertEqual(try store.load(), tokens)
  }

  func test_debugAndReleaseUseDifferentKeychainService() {
    #if DEBUG
      XCTAssertNotEqual(KeychainTokenStore.defaultService, "com.tpanh.EnglishUnlocked.auth")
      XCTAssertTrue(KeychainTokenStore.defaultService.hasPrefix("com.tpanh.EnglishUnlocked.auth"))
    #endif
  }
}
