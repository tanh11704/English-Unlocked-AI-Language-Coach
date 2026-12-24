import Security
import XCTest

@testable import EnglishUnlocked

/// Keychain giả: trả kết quả định sẵn cho copyMatching và delete, đếm số lần delete.
final class ScriptedKeychainAPI: KeychainItemAPI, @unchecked Sendable {
  private let lock = NSLock()
  private let copyResult: (OSStatus, CFTypeRef?)
  private let deleteStatus: OSStatus
  private var _deleteCalls = 0
  var deleteCalls: Int { lock.withLock { _deleteCalls } }

  init(copy: (OSStatus, CFTypeRef?), deleteStatus: OSStatus = errSecSuccess) {
    copyResult = copy
    self.deleteStatus = deleteStatus
  }

  func copyMatching(_ query: [String: Any]) -> (OSStatus, CFTypeRef?) { copyResult }
  func update(_ query: [String: Any], _ attributes: [String: Any]) -> OSStatus { errSecSuccess }
  func add(_ attributes: [String: Any]) -> OSStatus { errSecSuccess }
  func delete(_ query: [String: Any]) -> OSStatus {
    lock.withLock { _deleteCalls += 1 }
    return deleteStatus
  }
}

/// /verify EUALC-123 lần 4: dữ liệu Keychain hỏng không được làm người học kẹt ở màn "Mở khóa iPhone".
/// Keychain đang khóa thì tuyệt đối không xóa token.
@MainActor
final class KeychainCorruptionTests: XCTestCase {
  private let garbage = Data("not json".utf8) as CFData

  func test_load_corruptedData_deletesItemAndReturnsNil() throws {
    let api = ScriptedKeychainAPI(copy: (errSecSuccess, garbage))
    let sut = KeychainTokenStore(service: "test", api: api)

    XCTAssertNil(try sut.load())
    XCTAssertEqual(api.deleteCalls, 1)
  }

  func test_load_itemIsNotData_deletesItemAndReturnsNil() throws {
    let api = ScriptedKeychainAPI(copy: (errSecSuccess, "text" as CFString))
    let sut = KeychainTokenStore(service: "test", api: api)

    XCTAssertNil(try sut.load())
    XCTAssertEqual(api.deleteCalls, 1)
  }

  func test_load_whenKeychainLocked_throwsAndNeverDeletes() {
    let api = ScriptedKeychainAPI(copy: (errSecInteractionNotAllowed, nil))
    let sut = KeychainTokenStore(service: "test", api: api)

    XCTAssertThrowsError(try sut.load()) { error in
      XCTAssertEqual(error as? KeychainError, .unexpectedStatus(errSecInteractionNotAllowed))
    }
    XCTAssertEqual(api.deleteCalls, 0)
  }

  func test_load_corruptedButDeleteFails_throwsInsteadOfReportingNoTokens() {
    let api = ScriptedKeychainAPI(
      copy: (errSecSuccess, garbage), deleteStatus: errSecInteractionNotAllowed)
    let sut = KeychainTokenStore(service: "test", api: api)

    XCTAssertThrowsError(try sut.load()) { error in
      XCTAssertEqual(error as? KeychainError, .unexpectedStatus(errSecInteractionNotAllowed))
    }
    XCTAssertEqual(api.deleteCalls, 1)
  }

  func test_load_itemNotFound_returnsNilWithoutDeleting() throws {
    let api = ScriptedKeychainAPI(copy: (errSecItemNotFound, nil))
    let sut = KeychainTokenStore(service: "test", api: api)

    XCTAssertNil(try sut.load())
    XCTAssertEqual(api.deleteCalls, 0)
  }

  func test_realKeychain_corruptedItem_showsLoginAndRemovesItem() throws {
    let service = "com.tpanh.EnglishUnlocked.tests.\(UUID().uuidString)"
    let query: [String: Any] = [
      kSecClass as String: kSecClassGenericPassword,
      kSecAttrService as String: service,
      kSecAttrAccount as String: "tokens",
    ]
    var attributes = query
    attributes[kSecValueData as String] = garbage
    XCTAssertEqual(SecItemAdd(attributes as CFDictionary, nil), errSecSuccess)
    addTeardownBlock { SecItemDelete(query as CFDictionary) }

    let sut = AppState(
      store: KeychainTokenStore(service: service), notifications: NotificationCenter())

    XCTAssertEqual(sut.phase, .signedOut(nil))
    XCTAssertEqual(SecItemCopyMatching(query as CFDictionary, nil), errSecItemNotFound)
  }
}
