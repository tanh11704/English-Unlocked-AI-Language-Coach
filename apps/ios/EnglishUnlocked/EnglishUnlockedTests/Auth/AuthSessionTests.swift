import XCTest

@testable import EnglishUnlocked

final class AuthSessionTests: XCTestCase {
  private let old = AuthTokens(accessToken: "a1", refreshToken: "r1")
  private let rotated = AuthTokens(accessToken: "a2", refreshToken: "r2")

  private final class Flag: @unchecked Sendable {
    private let lock = NSLock()
    private var value = false
    var isSet: Bool { lock.withLock { value } }
    func set() { lock.withLock { value = true } }
  }

  /// Backend giả: chỉ chấp nhận access token "a2".
  private static func callAPI(_ token: String) async throws -> String {
    guard token == "a2" else { throw Unauthorized() }
    return "ok:\(token)"
  }

  func test_rotates_once_and_retries() async throws {
    let store = InMemoryTokenStore(old)
    let repository = StubAuthRepository()
    let rotated = rotated
    repository.refreshHandler = { _ in rotated }
    let sut = AuthSession(repository: repository, store: store, onSessionExpired: {})

    let result = try await sut.perform(Self.callAPI)

    XCTAssertEqual(result, "ok:a2")
    XCTAssertEqual(try store.load(), rotated)
    XCTAssertEqual(repository.refreshCalls, ["r1"])
  }

  func test_concurrent_401_single_refresh() async throws {
    let store = InMemoryTokenStore(old)
    let repository = StubAuthRepository()
    let rotated = rotated
    repository.refreshHandler = { _ in
      try await Task.sleep(for: .milliseconds(100))
      return rotated
    }
    let sut = AuthSession(repository: repository, store: store, onSessionExpired: {})

    let results = try await withThrowingTaskGroup(of: String.self) { group in
      for _ in 0..<5 { group.addTask { try await sut.perform(Self.callAPI) } }
      return try await group.reduce(into: []) { $0.append($1) }
    }

    XCTAssertEqual(results, Array(repeating: "ok:a2", count: 5))
    XCTAssertEqual(repository.refreshCalls, ["r1"])
  }

  func test_refreshRejected_clearsSession() async throws {
    let store = InMemoryTokenStore(old)
    let repository = StubAuthRepository()
    repository.refreshHandler = { _ in throw AuthError.sessionExpired }
    let expired = Flag()
    let sut = AuthSession(repository: repository, store: store, onSessionExpired: { expired.set() })

    do {
      _ = try await sut.perform(Self.callAPI)
      XCTFail("phải báo hết phiên")
    } catch {
      XCTAssertEqual(error as? AuthError, .sessionExpired)
    }
    XCTAssertNil(try store.load())
    XCTAssertTrue(expired.isSet)
  }

  func test_refreshOffline_keepsSession() async throws {
    let store = InMemoryTokenStore(old)
    let repository = StubAuthRepository()
    repository.refreshHandler = { _ in throw URLError(.notConnectedToInternet) }
    let expired = Flag()
    let sut = AuthSession(repository: repository, store: store, onSessionExpired: { expired.set() })

    do {
      _ = try await sut.perform(Self.callAPI)
      XCTFail("phải báo offline")
    } catch {
      XCTAssertEqual(error as? AuthError, .offline)
    }
    XCTAssertEqual(try store.load(), old)
    XCTAssertFalse(expired.isSet)
  }
}
