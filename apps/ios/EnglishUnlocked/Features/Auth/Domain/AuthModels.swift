import Foundation

/// Cặp token do backend cấp. Chỉ lưu trong Keychain, không log.
struct AuthTokens: Equatable, Sendable, Codable {
  let accessToken: String
  let refreshToken: String
}

enum AuthError: Error, Equatable, Sendable {
  /// Mọi lỗi đăng nhập trả cùng một lỗi để chống dò email (xem API_SPEC `login`).
  case invalidCredentials
  /// Máy không có mạng. Không được coi là hết phiên.
  case offline
  /// Có mạng nhưng không gọi được server.
  case network
  /// Refresh token bị từ chối, phải đăng nhập lại.
  case sessionExpired
  case server
  /// Không đọc hoặc ghi được Keychain. Không phải hết phiên.
  case storage

  init(_ error: URLError) {
    switch error.code {
    case .notConnectedToInternet, .networkConnectionLost, .dataNotAllowed, .internationalRoamingOff:
      self = .offline
    default:
      self = .network
    }
  }
}

protocol AuthRepository: Sendable {
  func login(email: String, password: String) async throws -> AuthTokens
  /// Đổi refresh token lấy cặp mới (xoay vòng). Refresh token cũ hết hiệu lực.
  func refresh(refreshToken: String) async throws -> AuthTokens
}

protocol TokenStore: Sendable {
  func load() throws -> AuthTokens?
  func save(_ tokens: AuthTokens) throws
  func clear() throws
}
