import UIKit
import XCTest

@testable import EnglishUnlocked

/// /verify EUALC-123 lần 4: cài lại app rồi mở khi máy chưa mở khóa thì chưa xóa được token của lần cài trước.
/// Token đó không bao giờ được dùng; mở khóa xong phải xóa lại rồi mới cho đăng nhập.
final class ProtectedDataSwitch: @unchecked Sendable {
  private let lock = NSLock()
  private var _available: Bool
  init(_ available: Bool) { _available = available }
  var available: Bool {
    get { lock.withLock { _available } }
    set { lock.withLock { _available = newValue } }
  }
}

@MainActor
final class FreshInstallGuardedTokenStoreTests: XCTestCase {
  private var suiteName: String!
  private var defaults: UserDefaults!
  private let previousInstall = AuthTokens(accessToken: "old-a", refreshToken: "old-r")

  override func setUp() {
    suiteName = "test.\(UUID().uuidString)"
    defaults = UserDefaults(suiteName: suiteName)
  }

  override func tearDown() {
    defaults.removePersistentDomain(forName: suiteName)
  }

  func test_resetFailed_neverReturnsPreviousInstallToken_thenClearsOnRetry() throws {
    let keychain = ControllableTokenStore(previousInstall)
    keychain.clearFails = true
    let sut = FreshInstallGuardedTokenStore(
      defaults: defaults, store: keychain, isProtectedDataAvailable: { true })

    XCTAssertThrowsError(try sut.load())
    XCTAssertFalse(defaults.bool(forKey: FreshInstallTokenReset.key))

    keychain.clearFails = false
    XCTAssertNil(try sut.load())
    XCTAssertNil(keychain.stored)
    XCTAssertTrue(defaults.bool(forKey: FreshInstallTokenReset.key))
  }

  func test_lockedAtFirstLaunch_unlockShowsLogin_notPreviousInstallSession() {
    let keychain = ControllableTokenStore(previousInstall)
    keychain.loadFails = true
    keychain.clearFails = true
    let center = NotificationCenter()
    let sut = AppState(
      store: FreshInstallGuardedTokenStore(
        defaults: defaults, store: keychain, isProtectedDataAvailable: { true }),
      notifications: center)
    XCTAssertEqual(sut.phase, .storageUnavailable)

    keychain.loadFails = false
    keychain.clearFails = false
    center.post(name: UIApplication.protectedDataDidBecomeAvailableNotification, object: nil)

    XCTAssertEqual(sut.phase, .signedOut(nil))
    XCTAssertNil(keychain.stored)
  }

  func test_afterReset_tokensOfThisInstallAreKept() throws {
    let keychain = ControllableTokenStore(nil)
    let fresh = AuthTokens(accessToken: "a", refreshToken: "r")
    try FreshInstallGuardedTokenStore(
      defaults: defaults, store: keychain, isProtectedDataAvailable: { true }
    ).save(fresh)

    let nextLaunch = FreshInstallGuardedTokenStore(
      defaults: defaults, store: keychain, isProtectedDataAvailable: { true })

    XCTAssertEqual(try nextLaunch.load(), fresh)
  }

  /// Trước lần mở khóa đầu tiên, UserDefaults có thể đọc ra "chưa đặt" dù cờ đã đặt. Không được xóa token lúc đó.
  func test_protectedDataUnavailable_throwsWithoutDeleting_andDoesNotSetFlag() {
    let keychain = ControllableTokenStore(previousInstall)
    let protected = ProtectedDataSwitch(false)
    let sut = FreshInstallGuardedTokenStore(
      defaults: defaults, store: keychain, isProtectedDataAvailable: { protected.available })

    XCTAssertThrowsError(try sut.load())
    XCTAssertThrowsError(try sut.save(AuthTokens(accessToken: "n", refreshToken: "n")))
    XCTAssertEqual(keychain.clearCalls, 0)
    XCTAssertEqual(keychain.stored, previousInstall)
    XCTAssertFalse(defaults.bool(forKey: FreshInstallTokenReset.key))
  }

  /// Mở khóa xong mới đọc được cờ thật: cờ đã đặt nghĩa là token của lần cài này, giữ lại và vào thẳng.
  func test_afterUnlock_flagWasActuallySet_keepsTokenAndSignsIn() {
    let keychain = ControllableTokenStore(previousInstall)
    let protected = ProtectedDataSwitch(false)
    let center = NotificationCenter()
    let sut = AppState(
      store: FreshInstallGuardedTokenStore(
        defaults: defaults, store: keychain, isProtectedDataAvailable: { protected.available }),
      notifications: center)
    XCTAssertEqual(sut.phase, .storageUnavailable)

    defaults.set(true, forKey: FreshInstallTokenReset.key)
    protected.available = true
    center.post(name: UIApplication.protectedDataDidBecomeAvailableNotification, object: nil)

    XCTAssertEqual(sut.phase, .signedIn)
    XCTAssertEqual(keychain.stored, previousInstall)
    XCTAssertEqual(keychain.clearCalls, 0)
  }
}
