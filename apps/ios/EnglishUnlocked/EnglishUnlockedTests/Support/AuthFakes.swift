import Foundation

@testable import EnglishUnlocked

final class InMemoryTokenStore: TokenStore, @unchecked Sendable {
  private let lock = NSLock()
  private var tokens: AuthTokens?

  init(_ tokens: AuthTokens? = nil) { self.tokens = tokens }

  func load() throws -> AuthTokens? { lock.withLock { tokens } }
  func save(_ tokens: AuthTokens) throws { lock.withLock { self.tokens = tokens } }
  func clear() throws { lock.withLock { tokens = nil } }
}

final class StubAuthRepository: AuthRepository, @unchecked Sendable {
  private let lock = NSLock()
  var loginResult: Result<AuthTokens, Error> = .failure(AuthError.server)
  var refreshHandler: (String) async throws -> AuthTokens = { _ in throw AuthError.server }
  private var _refreshCalls: [String] = []
  var refreshCalls: [String] { lock.withLock { _refreshCalls } }

  func login(email: String, password: String) async throws -> AuthTokens {
    try loginResult.get()
  }

  func refresh(refreshToken: String) async throws -> AuthTokens {
    lock.withLock { _refreshCalls.append(refreshToken) }
    return try await refreshHandler(refreshToken)
  }
}

/// Keychain lỗi (ví dụ máy chưa mở khóa lần đầu).
final class FailingTokenStore: TokenStore {
  struct Failure: Error {}
  func load() throws -> AuthTokens? { throw Failure() }
  func save(_ tokens: AuthTokens) throws { throw Failure() }
  func clear() throws { throw Failure() }
}

/// Keychain có thể tạm không đọc hoặc không xóa được (S2, /verify EUALC-123 lần 3).
final class ControllableTokenStore: TokenStore, @unchecked Sendable {
  struct Failure: Error {}
  private let lock = NSLock()
  private var tokens: AuthTokens?
  private var _loadFails = false
  private var _clearFails = false
  private var _clearCalls = 0

  init(_ tokens: AuthTokens?) { self.tokens = tokens }

  var loadFails: Bool {
    get { lock.withLock { _loadFails } }
    set { lock.withLock { _loadFails = newValue } }
  }
  var clearFails: Bool {
    get { lock.withLock { _clearFails } }
    set { lock.withLock { _clearFails = newValue } }
  }
  var clearCalls: Int { lock.withLock { _clearCalls } }
  var stored: AuthTokens? { lock.withLock { tokens } }

  func load() throws -> AuthTokens? {
    try lock.withLock {
      if _loadFails { throw Failure() }
      return tokens
    }
  }

  func save(_ tokens: AuthTokens) throws { lock.withLock { self.tokens = tokens } }

  func clear() throws {
    try lock.withLock {
      _clearCalls += 1
      if _clearFails { throw Failure() }
      tokens = nil
    }
  }
}
