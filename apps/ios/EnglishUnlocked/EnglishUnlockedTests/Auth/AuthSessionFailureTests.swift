import XCTest

@testable import EnglishUnlocked

/// S1 (/verify EUALC-123): lỗi hạ tầng khi refresh không được đăng xuất người học.
final class AuthSessionFailureTests: XCTestCase {
  private let old = AuthTokens(accessToken: "a1", refreshToken: "r1")

  private final class Counter: @unchecked Sendable {
    private let lock = NSLock()
    private var value = 0
    var count: Int { lock.withLock { value } }
    func increment() { lock.withLock { value += 1 } }
  }

  private static func callAPI(_ token: String) async throws -> String {
    guard token == "a2" else { throw Unauthorized() }
    return "ok:\(token)"
  }

  private func perform(_ sut: AuthSession) async -> Error? {
    do {
      _ = try await sut.perform(Self.callAPI)
      return nil
    } catch {
      return error
    }
  }

  func test_refreshServerError_keepsSession() async throws {
    let store = InMemoryTokenStore(old)
    let repository = StubAuthRepository()
    repository.refreshHandler = { _ in throw AuthError.server }
    let expired = Counter()
    let sut = AuthSession(repository: repository, store: store) { expired.increment() }

    let error = await perform(sut)

    XCTAssertEqual(error as? AuthError, .server)
    XCTAssertEqual(try store.load(), old)
    XCTAssertEqual(expired.count, 0)
  }

  func test_refreshUnknownError_isNetwork_andKeepsSession() async throws {
    let store = InMemoryTokenStore(old)
    let repository = StubAuthRepository()
    repository.refreshHandler = { _ in throw NSError(domain: "decoding", code: 1) }
    let expired = Counter()
    let sut = AuthSession(repository: repository, store: store) { expired.increment() }

    let error = await perform(sut)

    XCTAssertEqual(error as? AuthError, .network)
    XCTAssertEqual(try store.load(), old)
    XCTAssertEqual(expired.count, 0)
  }

  func test_concurrent401_offline_everyCallerGetsOffline() async throws {
    let store = InMemoryTokenStore(old)
    let repository = StubAuthRepository()
    repository.refreshHandler = { _ in
      try await Task.sleep(for: .milliseconds(100))
      throw URLError(.notConnectedToInternet)
    }
    let sut = AuthSession(repository: repository, store: store) {}

    let errors = await withTaskGroup(of: AuthError?.self) { group in
      for _ in 0..<5 {
        group.addTask {
          do {
            _ = try await sut.perform(Self.callAPI)
            return nil
          } catch {
            return error as? AuthError
          }
        }
      }
      return await group.reduce(into: [AuthError?]()) { $0.append($1) }
    }

    XCTAssertEqual(errors, Array(repeating: .offline, count: 5))
    XCTAssertEqual(repository.refreshCalls.count, 1)
    XCTAssertEqual(try store.load(), old)
  }

  func test_unauthorizedAgainAfterRefresh_expiresOnce() async throws {
    let store = InMemoryTokenStore(old)
    let repository = StubAuthRepository()
    repository.refreshHandler = { _ in
      AuthTokens(accessToken: "a-still-rejected", refreshToken: "r2")
    }
    let expired = Counter()
    let sut = AuthSession(repository: repository, store: store) { expired.increment() }

    let error = await perform(sut)

    XCTAssertEqual(error as? AuthError, .sessionExpired)
    XCTAssertNil(try store.load())
    XCTAssertEqual(expired.count, 1)
  }

  private actor Gate {
    private var continuation: CheckedContinuation<Void, Never>?
    private var isOpen = false
    private(set) var isWaiting = false

    func wait() async {
      guard !isOpen else { return }
      isWaiting = true
      await withCheckedContinuation { continuation = $0 }
    }

    func open() {
      isOpen = true
      continuation?.resume()
      continuation = nil
    }
  }

  func test_late401_afterSessionExpired_doesNotRefreshAgain() async throws {
    let store = InMemoryTokenStore(old)
    let repository = StubAuthRepository()
    repository.refreshHandler = { _ in throw AuthError.sessionExpired }
    let expired = Counter()
    let sut = AuthSession(repository: repository, store: store) { expired.increment() }
    let gate = Gate()

    // Request A gửi bằng token cũ, nhận 401 muộn sau khi phiên đã hết.
    let late = Task { () -> Error? in
      do {
        _ = try await sut.perform { _ -> String in
          await gate.wait()
          throw Unauthorized()
        }
        return nil
      } catch {
        return error
      }
    }
    while await !gate.isWaiting { await Task.yield() }

    // Request B: refresh bị từ chối → hết phiên.
    _ = await perform(sut)
    await gate.open()
    let lateError = await late.value

    XCTAssertEqual(lateError as? AuthError, .sessionExpired)
    XCTAssertEqual(repository.refreshCalls, ["r1"])
    XCTAssertEqual(expired.count, 1)
  }
}
