import Foundation

/// Dùng khi bản build chưa cấu hình `API_BASE_URL`: báo lỗi kết nối thay vì crash.
struct UnavailableAuthRepository: AuthRepository {
  func login(email: String, password: String) async throws -> AuthTokens { throw AuthError.network }
  func refresh(refreshToken: String) async throws -> AuthTokens { throw AuthError.sessionExpired }
}
