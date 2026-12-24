import XCTest

@testable import EnglishUnlocked

final class KeychainTokenStoreTests: XCTestCase {
  private var sut: KeychainTokenStore!

  override func setUpWithError() throws {
    sut = KeychainTokenStore(service: "com.tpanh.EnglishUnlocked.tests.\(UUID().uuidString)")
  }

  override func tearDownWithError() throws {
    try sut.clear()
  }

  func test_saveThenLoad_returnsSameTokens() throws {
    let tokens = AuthTokens(accessToken: "a1", refreshToken: "r1")
    try sut.save(tokens)
    XCTAssertEqual(try sut.load(), tokens)
  }

  func test_saveTwice_overwrites() throws {
    try sut.save(AuthTokens(accessToken: "a1", refreshToken: "r1"))
    try sut.save(AuthTokens(accessToken: "a2", refreshToken: "r2"))
    XCTAssertEqual(try sut.load(), AuthTokens(accessToken: "a2", refreshToken: "r2"))
  }

  func test_clear_removesTokens() throws {
    try sut.save(AuthTokens(accessToken: "a1", refreshToken: "r1"))
    try sut.clear()
    XCTAssertNil(try sut.load())
  }
}
