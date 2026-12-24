import UIKit
import XCTest

@testable import EnglishUnlocked

/// S2 (/verify EUALC-123 lần 3): không đọc hoặc không xóa được Keychain thì không được coi là đã đăng xuất.
@MainActor
final class AppStateStorageTests: XCTestCase {
  private let tokens = AuthTokens(accessToken: "a", refreshToken: "r")

  func test_keychainUnreadableAtLaunch_showsStorageUnavailable_andKeepsTokens() {
    let store = ControllableTokenStore(tokens)
    store.loadFails = true

    let sut = AppState(store: store, notifications: NotificationCenter())

    XCTAssertEqual(sut.phase, .storageUnavailable)
    XCTAssertEqual(store.clearCalls, 0)
    XCTAssertEqual(store.stored, tokens)
  }

  func test_retry_whenKeychainReadable_signsIn() {
    let store = ControllableTokenStore(tokens)
    store.loadFails = true
    let sut = AppState(store: store, notifications: NotificationCenter())

    store.loadFails = false
    sut.retryStorage()

    XCTAssertEqual(sut.phase, .signedIn)
  }

  func test_retry_whenStillUnreadable_staysUnavailable() {
    let store = ControllableTokenStore(tokens)
    store.loadFails = true
    let sut = AppState(store: store, notifications: NotificationCenter())

    sut.retryStorage()

    XCTAssertEqual(sut.phase, .storageUnavailable)
    XCTAssertEqual(store.clearCalls, 0)
  }

  func test_deviceUnlock_retriesAutomatically() {
    let center = NotificationCenter()
    let store = ControllableTokenStore(tokens)
    store.loadFails = true
    let sut = AppState(store: store, notifications: center)

    store.loadFails = false
    center.post(name: UIApplication.protectedDataDidBecomeAvailableNotification, object: nil)

    XCTAssertEqual(sut.phase, .signedIn)
  }

  func test_deviceUnlock_withNoTokens_showsLogin() {
    let center = NotificationCenter()
    let store = ControllableTokenStore(nil)
    store.loadFails = true
    let sut = AppState(store: store, notifications: center)

    store.loadFails = false
    center.post(name: UIApplication.protectedDataDidBecomeAvailableNotification, object: nil)

    XCTAssertEqual(sut.phase, .signedOut(nil))
  }

  func test_signOutClearFails_staysSignedIn_andReportsError() {
    let store = ControllableTokenStore(tokens)
    let sut = AppState(store: store, notifications: NotificationCenter())
    store.clearFails = true

    sut.signOut()

    XCTAssertEqual(sut.phase, .signedIn)
    XCTAssertTrue(sut.signOutFailed)
    XCTAssertEqual(store.stored, tokens)
  }

  func test_signOutRetry_afterFailure_signsOut() {
    let store = ControllableTokenStore(tokens)
    let sut = AppState(store: store, notifications: NotificationCenter())
    store.clearFails = true
    sut.signOut()

    store.clearFails = false
    sut.signOut()

    XCTAssertEqual(sut.phase, .signedOut(nil))
    XCTAssertFalse(sut.signOutFailed)
    XCTAssertNil(store.stored)
  }

  func test_signOutFailsTwice_bumpsVersionForVoiceOverEachTime() {
    let store = ControllableTokenStore(tokens)
    let sut = AppState(store: store, notifications: NotificationCenter())
    store.clearFails = true

    sut.signOut()
    sut.signOut()

    XCTAssertEqual(sut.signOutFailureVersion, 2)
  }
}
