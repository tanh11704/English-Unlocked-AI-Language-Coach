import Foundation
import Observation

enum LoginMessage: Equatable {
  case invalidCredentials
  case sessionExpired
  case offline
  case network
  case generic

  init(_ error: AuthError) {
    switch error {
    case .invalidCredentials: self = .invalidCredentials
    case .sessionExpired: self = .sessionExpired
    case .offline: self = .offline
    case .network: self = .network
    case .server, .storage: self = .generic
    }
  }
}

@MainActor
@Observable
final class LoginViewModel {
  var email = ""
  var password = ""
  private(set) var isSubmitting = false
  private(set) var message: LoginMessage? {
    didSet { if message != nil { messageVersion += 1 } }
  }
  /// Tăng mỗi lần hiện thông báo, kể cả khi trùng nội dung, để VoiceOver đọc lại.
  private(set) var messageVersion = 0

  private let repository: AuthRepository
  private let store: TokenStore
  private let onSignedIn: @MainActor () -> Void

  init(
    repository: AuthRepository,
    store: TokenStore,
    initialMessage: LoginMessage? = nil,
    onSignedIn: @escaping @MainActor () -> Void
  ) {
    self.repository = repository
    self.store = store
    self.onSignedIn = onSignedIn
    defer { self.message = initialMessage }
  }

  var canSubmit: Bool {
    !isSubmitting && !email.trimmingCharacters(in: .whitespaces).isEmpty && !password.isEmpty
  }

  func submit() async {
    guard !isSubmitting else { return }
    isSubmitting = true
    defer { isSubmitting = false }
    do {
      let tokens = try await repository.login(
        email: email.trimmingCharacters(in: .whitespaces), password: password)
      try store.save(tokens)
      message = nil
      onSignedIn()
    } catch let error as AuthError {
      message = LoginMessage(error)
    } catch let error as URLError {
      message = LoginMessage(AuthError(error))
    } catch {
      message = .generic
    }
  }
}
