import Foundation
import OpenAPIRuntime
import OpenAPIURLSession

/// Gọi backend qua client sinh từ API_SPEC.yaml.
struct RemoteAuthRepository: AuthRepository {
  private let client: Client

  init(serverURL: URL, session: URLSession = .shared) {
    client = Client(
      serverURL: serverURL,
      transport: URLSessionTransport(configuration: .init(session: session)))
  }

  func login(email: String, password: String) async throws -> AuthTokens {
    let output: Operations.login.Output
    do {
      output = try await client.login(body: .json(.init(email: email, password: password)))
    } catch {
      throw Self.map(error)
    }
    switch output {
    case .ok(let ok):
      let body = try ok.body.json
      return AuthTokens(accessToken: body.accessToken, refreshToken: body.refreshToken)
    case .unauthorized, .badRequest:
      // Mọi lỗi đăng nhập là 401 (chống dò email). 400 chỉ xảy ra khi email sai định dạng, cũng là
      // thông tin đăng nhập sai với người học nên dùng cùng thông báo.
      throw AuthError.invalidCredentials
    case .internalServerError, .undocumented:
      throw AuthError.server
    }
  }

  /// API chưa có endpoint đổi refresh token (EUALC-137). Đến lúc đó phiên kết thúc khi access token hết hạn.
  func refresh(refreshToken: String) async throws -> AuthTokens {
    throw AuthError.sessionExpired
  }

  private static func map(_ error: Error) -> AuthError {
    if let clientError = error as? ClientError {
      return map(clientError.underlyingError)
    }
    if let urlError = error as? URLError {
      return AuthError(urlError)
    }
    return .network
  }
}
