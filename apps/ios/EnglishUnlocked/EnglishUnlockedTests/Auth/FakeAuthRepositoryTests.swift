#if DEBUG
  import XCTest
  @testable import EnglishUnlocked

  final class FakeAuthRepositoryTests: XCTestCase {
    func test_demoAccount_logsIn() async throws {
      let sut = FakeAuthRepository()
      let tokens = try await sut.login(email: "an@example.com", password: "mat-khau-dung")
      XCTAssertFalse(tokens.accessToken.isEmpty)
      XCTAssertFalse(tokens.refreshToken.isEmpty)
    }

    func test_wrongPassword_isInvalidCredentials() async {
      let sut = FakeAuthRepository()
      do {
        _ = try await sut.login(email: "an@example.com", password: "sai")
        XCTFail("phải từ chối")
      } catch {
        XCTAssertEqual(error as? AuthError, .invalidCredentials)
      }
    }

    func test_refresh_rotates_and_rejectsReusedToken() async throws {
      let sut = FakeAuthRepository()
      let first = try await sut.login(email: "an@example.com", password: "mat-khau-dung")

      let second = try await sut.refresh(refreshToken: first.refreshToken)
      XCTAssertNotEqual(second.refreshToken, first.refreshToken)
      XCTAssertNotEqual(second.accessToken, first.accessToken)

      do {
        _ = try await sut.refresh(refreshToken: first.refreshToken)
        XCTFail("refresh token cũ phải hết hiệu lực")
      } catch {
        XCTAssertEqual(error as? AuthError, .sessionExpired)
      }
    }
  }
#endif
