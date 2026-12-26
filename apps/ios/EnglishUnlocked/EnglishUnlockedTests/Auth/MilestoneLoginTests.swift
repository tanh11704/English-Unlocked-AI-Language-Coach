#if M0_SMOKE && !DEBUG && targetEnvironment(simulator)
  import XCTest
  @testable import EnglishUnlocked

  /// EUALC-25. Chỉ chạy trên simulator riêng với tài khoản thử của backend local.
  final class MilestoneLoginTests: XCTestCase {
    @MainActor
    func testLoginAndRestoreSession() async throws {
      let url = try XCTUnwrap(AppConfig.apiBaseURL)
      guard url.host == "127.0.0.1" else {
        return XCTFail("M0 requires a local backend")
      }
      let app = AppEnvironment()
      guard app.appState.phase == .signedOut(nil) else {
        return XCTFail("Use a clean simulator")
      }
      XCTAssertTrue(app.authRepository is RemoteAuthRepository)
      let login = app.makeLoginViewModel(message: nil)
      login.email = "m025@example.com"
      login.password = "M025-wrong-password"
      await login.submit()
      XCTAssertEqual(login.message, .invalidCredentials)
      XCTAssertEqual(app.appState.phase, .signedOut(nil))

      defer { app.appState.signOut() }
      login.password = "M025-demo-only!"
      await login.submit()
      XCTAssertNil(login.message)
      XCTAssertEqual(app.appState.phase, .signedIn)
      XCTAssertEqual(AppEnvironment().appState.phase, .signedIn)
    }
  }
#endif
