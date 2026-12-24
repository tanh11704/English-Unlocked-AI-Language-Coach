import XCTest

@testable import EnglishUnlocked

@MainActor
final class AppStateTests: XCTestCase {
  func test_noTokens_startsSignedOut() {
    XCTAssertEqual(AppState(store: InMemoryTokenStore()).phase, .signedOut(nil))
  }

  func test_storedTokens_startsSignedIn() {
    let sut = AppState(store: InMemoryTokenStore(AuthTokens(accessToken: "a", refreshToken: "r")))
    XCTAssertEqual(sut.phase, .signedIn)
  }

  func test_signIn_thenSessionExpired_showsMessage() {
    let sut = AppState(store: InMemoryTokenStore())
    sut.signIn()
    XCTAssertEqual(sut.phase, .signedIn)
    sut.sessionExpired()
    XCTAssertEqual(sut.phase, .signedOut(.sessionExpired))
  }

  func test_signOut_clearsTokens() throws {
    let store = InMemoryTokenStore(AuthTokens(accessToken: "a", refreshToken: "r"))
    let sut = AppState(store: store)
    sut.signOut()
    XCTAssertEqual(sut.phase, .signedOut(nil))
    XCTAssertNil(try store.load())
  }
}

final class AppTabTests: XCTestCase {
  func test_fiveTabs_inWebOrder_withLabelAndIcon() {
    XCTAssertEqual(
      AppTab.allCases.map(\.titleKey),
      ["nav.home", "nav.learn", "nav.ai", "nav.progress", "nav.profile"])
    let icons = AppTab.allCases.map(\.systemImage)
    XCTAssertFalse(icons.contains(""))
    XCTAssertEqual(Set(icons).count, icons.count)
  }
}
