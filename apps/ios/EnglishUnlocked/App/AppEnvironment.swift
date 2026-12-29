import Foundation
import UIKit

/// Composition root: nối Domain với Data cho app thật.
@MainActor
final class AppEnvironment {
  let tokenStore: TokenStore
  let authRepository: AuthRepository
  let appState: AppState
  let authSession: AuthSession
  let vocabulary: VocabularyRepository
  let learnerRepository: LearnerRepository

  init() {
    let tokenStore = FreshInstallGuardedTokenStore(
      marker: Self.installMarker, store: KeychainTokenStore(),
      isProtectedDataAvailable: Self.isProtectedDataAvailable)
    let authRepository = Self.makeAuthRepository()
    let appState = AppState(store: tokenStore)
    self.tokenStore = tokenStore
    self.authRepository = authRepository
    self.appState = appState
    let session = AuthSession(repository: authRepository, store: tokenStore) {
      @MainActor [weak appState] in
      appState?.sessionExpired()
    }
    authSession = session
    vocabulary = VocabularyRepository(auth: session, url: Self.usesFakeAuth ? nil : AppConfig.apiBaseURL)
    learnerRepository = LearnerRepository(
      auth: session, url: Self.usesFakeAuth ? nil : AppConfig.apiBaseURL)
  }

  nonisolated static let installMarker: InstallMarker = FileInstallMarker.standard

  /// Ngoài main thread thì trả false (an toàn: chưa xóa token cũ thì không dùng). Lần đọc đầu tiên luôn ở main
  /// vì AppState khởi tạo trên MainActor.
  nonisolated static let isProtectedDataAvailable: @Sendable () -> Bool = {
    guard Thread.isMainThread else { return false }
    return MainActor.assumeIsolated { UIApplication.shared.isProtectedDataAvailable }
  }

  static var usesFakeAuth: Bool {
    #if DEBUG
      true
    #else
      false
    #endif
  }

  private static func makeAuthRepository() -> AuthRepository {
    #if DEBUG
      // Auth giả đến khi EUALC-24 có backend đăng nhập thật.
      FakeAuthRepository()
    #else
      AppConfig.apiBaseURL.map { RemoteAuthRepository(serverURL: $0) }
        ?? UnavailableAuthRepository()
    #endif
  }

  func makeLoginViewModel(message: LoginMessage?) -> LoginViewModel {
    LoginViewModel(repository: authRepository, store: tokenStore, initialMessage: message) {
      [appState] in
      appState.signIn()
    }
  }
}
