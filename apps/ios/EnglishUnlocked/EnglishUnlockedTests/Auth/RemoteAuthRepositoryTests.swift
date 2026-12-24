import XCTest

@testable import EnglishUnlocked

final class RemoteAuthRepositoryTests: XCTestCase {
  private let serverURL = URL(string: "https://api.test.invalid")!

  private func makeSUT(_ reply: StubURLProtocol.Reply) -> RemoteAuthRepository {
    RemoteAuthRepository(serverURL: serverURL, session: StubURLProtocol.makeSession(reply))
  }

  func test_login_ok_returnsTokens_andPostsCredentials() async throws {
    let body = #"{"accessToken":"a1","refreshToken":"r1","tokenType":"Bearer","expiresIn":900}"#
    let sut = makeSUT(.init(status: 200, body: Data(body.utf8)))

    let tokens = try await sut.login(email: "an@example.com", password: "mat-khau-dung")

    XCTAssertEqual(tokens, AuthTokens(accessToken: "a1", refreshToken: "r1"))
    let request = try XCTUnwrap(StubURLProtocol.lastRequest)
    XCTAssertEqual(request.httpMethod, "POST")
    XCTAssertEqual(request.url?.path, "/api/v1/auth/login")
    let sent =
      try JSONSerialization.jsonObject(with: XCTUnwrap(StubURLProtocol.lastBody))
      as? [String: String]
    XCTAssertEqual(sent, ["email": "an@example.com", "password": "mat-khau-dung"])
  }

  func test_login_401_isInvalidCredentials() async {
    let problem = #"{"status":401,"errorCode":"IDENTITY_INVALID_CREDENTIALS"}"#
    let sut = makeSUT(
      .init(
        status: 401, headers: ["Content-Type": "application/problem+json"], body: Data(problem.utf8)
      ))
    await assertThrows(.invalidCredentials) {
      try await sut.login(email: "an@example.com", password: "x")
    }
  }

  func test_login_500_isServer() async {
    let sut = makeSUT(
      .init(
        status: 500, headers: ["Content-Type": "application/problem+json"], body: Data("{}".utf8)))
    await assertThrows(.server) { try await sut.login(email: "an@example.com", password: "x") }
  }

  func test_login_offline_isOffline() async {
    let sut = makeSUT(.init(error: URLError(.notConnectedToInternet)))
    await assertThrows(.offline) { try await sut.login(email: "an@example.com", password: "x") }
  }

  /// Chưa có endpoint refresh cho tới EUALC-137, nên phiên kết thúc khi access token hết hạn.
  func test_refresh_untilEndpointExists_expiresSession() async {
    let sut = makeSUT(.init())
    await assertThrows(.sessionExpired) { try await sut.refresh(refreshToken: "r1") }
  }

  private func assertThrows(
    _ expected: AuthError, file: StaticString = #filePath, line: UInt = #line,
    _ body: () async throws -> AuthTokens
  ) async {
    do {
      _ = try await body()
      XCTFail("phải ném \(expected)", file: file, line: line)
    } catch {
      XCTAssertEqual(error as? AuthError, expected, file: file, line: line)
    }
  }
}
