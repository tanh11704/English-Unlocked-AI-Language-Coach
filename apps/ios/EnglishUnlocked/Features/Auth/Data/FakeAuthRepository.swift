#if DEBUG
  import Foundation

  /// Auth giả chỉ có trong bản Debug, dùng đến khi EUALC-24 nối backend đăng nhập thật.
  /// Tài khoản thử giống stub của web: an@example.com / mat-khau-dung.
  actor FakeAuthRepository: AuthRepository {
    static let email = "an@example.com"
    static let password = "mat-khau-dung"
    /// Có trong mọi token giả. CI tìm chuỗi này trong bản Debug (đối chứng) và bắt buộc bản Release không có.
    static let buildMarker = "EUALC123-DEBUG-FAKE-AUTH-MARKER"

    private var currentRefreshToken: String?

    func login(email: String, password: String) async throws -> AuthTokens {
      let expected = ProcessInfo.processInfo.environment["EUALC_UI_TEST_PASSWORD"] ?? Self.password
      guard email.lowercased() == Self.email, password == expected else {
        throw AuthError.invalidCredentials
      }
      return issue()
    }

    /// Xoay vòng: chỉ refresh token mới nhất hợp lệ, dùng lại token cũ thì hết phiên.
    func refresh(refreshToken: String) async throws -> AuthTokens {
      guard refreshToken == currentRefreshToken else { throw AuthError.sessionExpired }
      return issue()
    }

    private func issue() -> AuthTokens {
      let tokens = AuthTokens(
        accessToken: "\(Self.buildMarker)-access-\(UUID().uuidString)",
        refreshToken: "\(Self.buildMarker)-refresh-\(UUID().uuidString)")
      currentRefreshToken = tokens.refreshToken
      return tokens
    }
  }
#endif
