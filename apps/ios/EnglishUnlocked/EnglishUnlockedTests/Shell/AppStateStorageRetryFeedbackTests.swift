import UIKit
import XCTest

@testable import EnglishUnlocked

/// Nit /verify EUALC-123 lần 4 (english-teacher): chạm Thử lại mà vẫn lỗi thì phải có phản hồi, VoiceOver đọc lại
/// mỗi lần. Lần thử tự động (mở khóa, quay lại foreground) lỗi thì không hiện, để không làm người học hoảng.
@MainActor
final class AppStateStorageRetryFeedbackTests: XCTestCase {
  private let tokens = AuthTokens(accessToken: "a", refreshToken: "r")

  private func unavailable() -> (AppState, ControllableTokenStore, NotificationCenter) {
    let store = ControllableTokenStore(tokens)
    store.loadFails = true
    let center = NotificationCenter()
    return (AppState(store: store, notifications: center), store, center)
  }

  func test_userRetryStillFailing_showsFeedback_andBumpsVersionEachTime() {
    let (sut, _, _) = unavailable()

    sut.retryStorageByUser()
    XCTAssertTrue(sut.storageRetryFailed)
    XCTAssertEqual(sut.storageRetryFailureVersion, 1)

    sut.retryStorageByUser()
    XCTAssertEqual(sut.storageRetryFailureVersion, 2)
  }

  func test_automaticRetryFailing_showsNoFeedback() {
    let (sut, _, center) = unavailable()

    center.post(name: UIApplication.protectedDataDidBecomeAvailableNotification, object: nil)
    sut.retryStorage()

    XCTAssertFalse(sut.storageRetryFailed)
    XCTAssertEqual(sut.storageRetryFailureVersion, 0)
  }

  func test_feedbackClearedWhenLeavingScreen() {
    let (sut, store, _) = unavailable()
    sut.retryStorageByUser()
    XCTAssertTrue(sut.storageRetryFailed)

    store.loadFails = false
    sut.retryStorage()

    XCTAssertEqual(sut.phase, .signedIn)
    XCTAssertFalse(sut.storageRetryFailed)
  }

  func test_userRetrySucceeding_signsInWithoutFeedback() {
    let (sut, store, _) = unavailable()
    store.loadFails = false

    sut.retryStorageByUser()

    XCTAssertEqual(sut.phase, .signedIn)
    XCTAssertFalse(sut.storageRetryFailed)
    XCTAssertEqual(sut.storageRetryFailureVersion, 0)
  }
}
