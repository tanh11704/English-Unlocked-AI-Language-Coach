import XCTest

@testable import EnglishUnlocked

/// S4 (/verify EUALC-123): sai mật khẩu lần hai vẫn phải báo lại cho VoiceOver.
@MainActor
final class LoginAnnouncementTests: XCTestCase {
  func test_sameErrorTwice_bumpsMessageVersionEachTime() async {
    let repository = StubAuthRepository()
    repository.loginResult = .failure(AuthError.invalidCredentials)
    let sut = LoginViewModel(repository: repository, store: InMemoryTokenStore()) {}
    sut.email = "an@example.com"
    sut.password = "sai"

    await sut.submit()
    let first = sut.messageVersion
    await sut.submit()

    XCTAssertEqual(sut.message, .invalidCredentials)
    XCTAssertEqual(first, 1)
    XCTAssertEqual(sut.messageVersion, 2)
  }

  func test_initialSessionExpiredMessage_isAnnounced() {
    let sut = LoginViewModel(
      repository: StubAuthRepository(), store: InMemoryTokenStore(), initialMessage: .sessionExpired
    ) {}
    XCTAssertEqual(sut.messageVersion, 1)
  }
}
