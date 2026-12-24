import XCTest

@testable import EnglishUnlocked

@MainActor
final class LoginViewModelTests: XCTestCase {
  private let tokens = AuthTokens(accessToken: "a1", refreshToken: "r1")

  private func makeSUT(
    _ result: Result<AuthTokens, Error>,
    store: InMemoryTokenStore = InMemoryTokenStore(),
    onSignedIn: @escaping @MainActor () -> Void = {}
  ) -> LoginViewModel {
    let repository = StubAuthRepository()
    repository.loginResult = result
    let sut = LoginViewModel(repository: repository, store: store, onSignedIn: onSignedIn)
    sut.email = "an@example.com"
    sut.password = "mat-khau-dung"
    return sut
  }

  func test_validCredentials_savesTokens() async throws {
    let store = InMemoryTokenStore()
    var signedIn = false
    let sut = makeSUT(.success(tokens), store: store) { signedIn = true }

    await sut.submit()

    XCTAssertEqual(try store.load(), tokens)
    XCTAssertTrue(signedIn)
    XCTAssertNil(sut.message)
    XCTAssertFalse(sut.isSubmitting)
  }

  func test_invalidCredentials_keepsEmail() async throws {
    let store = InMemoryTokenStore()
    var signedIn = false
    let sut = makeSUT(.failure(AuthError.invalidCredentials), store: store) { signedIn = true }

    await sut.submit()

    XCTAssertEqual(sut.message, .invalidCredentials)
    XCTAssertEqual(sut.email, "an@example.com")
    XCTAssertNil(try store.load())
    XCTAssertFalse(signedIn)
  }

  func test_offline_vs_network() async {
    let offline = makeSUT(.failure(URLError(.notConnectedToInternet)))
    await offline.submit()
    XCTAssertEqual(offline.message, .offline)

    let unreachable = makeSUT(.failure(URLError(.cannotConnectToHost)))
    await unreachable.submit()
    XCTAssertEqual(unreachable.message, .network)

    let server = makeSUT(.failure(AuthError.server))
    await server.submit()
    XCTAssertEqual(server.message, .generic)
  }
}
