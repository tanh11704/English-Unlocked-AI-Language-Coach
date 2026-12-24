import XCTest

@testable import EnglishUnlocked

/// Nit N1 (/verify EUALC-123 lần 3): chỉ xóa đúng cặp token vừa bị từ chối, không xóa phiên mới hơn.
final class AuthSessionStaleExpiryTests: XCTestCase {
  private let old = AuthTokens(accessToken: "a1", refreshToken: "r1")
  private let newer = AuthTokens(accessToken: "b1", refreshToken: "s1")

  private final class Counter: @unchecked Sendable {
    private let lock = NSLock()
    private var value = 0
    var count: Int { lock.withLock { value } }
    func increment() { lock.withLock { value += 1 } }
  }

  private actor Gate {
    private var continuation: CheckedContinuation<Void, Never>?
    private(set) var isWaiting = false

    func wait() async {
      isWaiting = true
      await withCheckedContinuation { continuation = $0 }
    }

    func open() {
      continuation?.resume()
      continuation = nil
    }
  }

  func test_rejectedRefresh_afterReLogin_keepsNewSession() async throws {
    let store = InMemoryTokenStore(old)
    let repository = StubAuthRepository()
    let gate = Gate()
    repository.refreshHandler = { _ in
      await gate.wait()
      throw AuthError.sessionExpired
    }
    let expired = Counter()
    let sut = AuthSession(repository: repository, store: store) { expired.increment() }

    let request = Task { () -> Error? in
      do {
        _ = try await sut.perform { _ -> String in throw Unauthorized() }
        return nil
      } catch {
        return error
      }
    }
    while await !gate.isWaiting { await Task.yield() }
    // Trong lúc refresh cũ đang chạy, người học đăng xuất rồi đăng nhập lại.
    try store.save(newer)
    await gate.open()
    let error = await request.value

    XCTAssertEqual(error as? AuthError, .sessionExpired)
    XCTAssertEqual(try store.load(), newer)
    XCTAssertEqual(expired.count, 0)
  }
}
