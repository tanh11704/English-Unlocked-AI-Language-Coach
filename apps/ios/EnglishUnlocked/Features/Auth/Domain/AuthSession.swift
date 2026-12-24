import Foundation

/// Request bị backend trả 401 vì access token không còn hợp lệ.
struct Unauthorized: Error, Equatable {}

/// Gắn access token vào request, xoay vòng refresh token khi gặp 401 và gộp các lần refresh đồng thời.
actor AuthSession {
  private let repository: AuthRepository
  private let store: TokenStore
  private let onSessionExpired: @Sendable () async -> Void
  private var refreshing: Task<AuthTokens, Error>?

  init(
    repository: AuthRepository,
    store: TokenStore,
    onSessionExpired: @escaping @Sendable () async -> Void
  ) {
    self.repository = repository
    self.store = store
    self.onSessionExpired = onSessionExpired
  }

  func perform<T: Sendable>(_ operation: @Sendable (String) async throws -> T) async throws -> T {
    guard let tokens = try loadTokens() else {
      await onSessionExpired()
      throw AuthError.sessionExpired
    }
    do {
      return try await operation(tokens.accessToken)
    } catch is Unauthorized {
      let fresh = try await refreshed(after: tokens)
      do {
        return try await operation(fresh.accessToken)
      } catch is Unauthorized {
        try await expire(rejected: fresh)
      }
    }
  }

  /// Chỉ một lần refresh chạy tại một thời điểm, mọi request đang chờ nhận cùng kết quả.
  /// Request nào gặp 401 sau khi token đã được xoay thì dùng luôn token mới.
  private func refreshed(after failed: AuthTokens) async throws -> AuthTokens {
    if let refreshing { return try await refreshing.value }
    // Phiên đã kết thúc trong lúc request này đang chạy: không refresh lại bằng token cũ.
    guard let current = try loadTokens() else { throw AuthError.sessionExpired }
    if current != failed { return current }

    let task = Task { try await self.rotate(current) }
    refreshing = task
    defer { refreshing = nil }
    return try await task.value
  }

  /// Chỉ khi backend từ chối refresh token mới kết thúc phiên. Lỗi mạng hoặc server giữ nguyên phiên.
  private func rotate(_ tokens: AuthTokens) async throws -> AuthTokens {
    do {
      let fresh = try await repository.refresh(refreshToken: tokens.refreshToken)
      do {
        try store.save(fresh)
      } catch {
        throw AuthError.storage
      }
      return fresh
    } catch let error as URLError {
      throw AuthError(error)
    } catch AuthError.sessionExpired, AuthError.invalidCredentials {
      try await expire(rejected: tokens)
    } catch let error as AuthError {
      throw error
    } catch {
      throw AuthError.network
    }
  }

  /// Chỉ kết thúc phiên nếu cặp token đang lưu đúng là cặp vừa bị từ chối:
  /// - nhiều request cùng gặp 401 sau refresh chỉ báo hết phiên một lần (request đầu đã xóa, các request sau thấy khác);
  /// - người học đã đăng nhập lại trong lúc refresh cũ đang chạy thì giữ phiên mới.
  private func expire(rejected: AuthTokens) async throws -> Never {
    guard try loadTokens() == rejected else { throw AuthError.sessionExpired }
    do {
      try store.clear()
    } catch {
      throw AuthError.storage
    }
    await onSessionExpired()
    throw AuthError.sessionExpired
  }

  /// Lỗi Keychain (ví dụ máy chưa mở khóa lần đầu) không phải hết phiên.
  private func loadTokens() throws -> AuthTokens? {
    do {
      return try store.load()
    } catch {
      throw AuthError.storage
    }
  }
}
