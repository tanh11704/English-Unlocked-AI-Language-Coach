import XCTest

@testable import EnglishUnlocked

/// Nit của /verify EUALC-123 lần 2.
final class AuthNitTests: XCTestCase {
  private let old = AuthTokens(accessToken: "a1", refreshToken: "r1")

  private final class Counter: @unchecked Sendable {
    private let lock = NSLock()
    private var value = 0
    var count: Int { lock.withLock { value } }
    func increment() { lock.withLock { value += 1 } }
  }

  private static func rejectAll(_ token: String) async throws -> String { throw Unauthorized() }

  func test_concurrent401AfterRefresh_endsSessionOnce() async throws {
    let store = InMemoryTokenStore(old)
    let repository = StubAuthRepository()
    repository.refreshHandler = { _ in
      try await Task.sleep(for: .milliseconds(100))
      return AuthTokens(accessToken: "a-still-rejected", refreshToken: "r2")
    }
    let expired = Counter()
    let sut = AuthSession(repository: repository, store: store) { expired.increment() }

    let errors = await withTaskGroup(of: AuthError?.self) { group in
      for _ in 0..<3 {
        group.addTask {
          do {
            _ = try await sut.perform(Self.rejectAll)
            return nil
          } catch {
            return error as? AuthError
          }
        }
      }
      return await group.reduce(into: [AuthError?]()) { $0.append($1) }
    }

    XCTAssertEqual(errors, Array(repeating: .sessionExpired, count: 3))
    XCTAssertEqual(expired.count, 1)
  }

  func test_keychainReadError_isAuthError_andKeepsSession() async {
    let expired = Counter()
    let sut = AuthSession(repository: StubAuthRepository(), store: FailingTokenStore()) {
      expired.increment()
    }
    do {
      _ = try await sut.perform(Self.rejectAll)
      XCTFail("phải ném lỗi")
    } catch {
      XCTAssertEqual(error as? AuthError, .storage)
    }
    XCTAssertEqual(expired.count, 0)
  }

  func test_freshInstall_clearFails_retriesNextLaunch() {
    let suite = "test.\(UUID().uuidString)"
    let defaults = UserDefaults(suiteName: suite)!
    defer { defaults.removePersistentDomain(forName: suite) }

    FreshInstallTokenReset(defaults: defaults, store: FailingTokenStore()).run()

    XCTAssertFalse(defaults.bool(forKey: FreshInstallTokenReset.key))
  }

  @MainActor
  func test_sessionExpired_whileSignedOut_keepsLoginScreenAsIs() {
    let sut = AppState(store: InMemoryTokenStore())
    sut.sessionExpired()
    XCTAssertEqual(sut.phase, .signedOut(nil))
  }
}
