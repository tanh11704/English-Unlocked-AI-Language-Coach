import Foundation
import OpenAPIURLSession

actor LearnerRepository {
  private let auth: AuthSession
  private let url: URL?
  #if DEBUG
    // Phiên giả chỉ dùng bộ nhớ, không gửi token Debug sang backend.
    private var preview: LearningProfile?
  #endif

  init(auth: AuthSession, url: URL?) {
    self.auth = auth
    self.url = url
  }

  func load() async throws -> LearningProfile? {
    #if DEBUG
      if url == nil { return preview }
    #endif
    return try await request { client in
      switch try await client.getLearnerProfile() {
      case .ok(let response): return try response.body.json
      case .noContent: return nil
      case .unauthorized: throw Unauthorized()
      default: throw AuthError.server
      }
    }
  }

  func save(_ profile: LearningProfile) async throws {
    #if DEBUG
      if url == nil {
        preview = profile
        return
      }
    #endif
    try await request { client in
      switch try await client.putLearnerProfile(body: .json(profile)) {
      case .ok: return
      case .unauthorized: throw Unauthorized()
      default: throw AuthError.server
      }
    }
  }

  private func request<T: Sendable>(
    _ perform: @Sendable (Client) async throws -> T
  ) async throws -> T {
    guard let url else { throw AuthError.server }
    return try await auth.perform { token in
      let client = Client(
        serverURL: url, transport: URLSessionTransport(),
        middlewares: [SessionAuthorization(token: token)])
      return try await perform(client)
    }
  }
}
