import Foundation
import Security

enum KeychainError: Error, Equatable {
  case unexpectedStatus(OSStatus)
}

/// Các lời gọi SecItem mà KeychainTokenStore dùng, tách ra để test giả lập Keychain bị khóa hoặc dữ liệu hỏng.
protocol KeychainItemAPI: Sendable {
  func copyMatching(_ query: [String: Any]) -> (OSStatus, CFTypeRef?)
  func update(_ query: [String: Any], _ attributes: [String: Any]) -> OSStatus
  func add(_ attributes: [String: Any]) -> OSStatus
  func delete(_ query: [String: Any]) -> OSStatus
}

struct SystemKeychainItemAPI: KeychainItemAPI {
  func copyMatching(_ query: [String: Any]) -> (OSStatus, CFTypeRef?) {
    var item: CFTypeRef?
    let status = SecItemCopyMatching(query as CFDictionary, &item)
    return (status, item)
  }

  func update(_ query: [String: Any], _ attributes: [String: Any]) -> OSStatus {
    SecItemUpdate(query as CFDictionary, attributes as CFDictionary)
  }

  func add(_ attributes: [String: Any]) -> OSStatus {
    SecItemAdd(attributes as CFDictionary, nil)
  }

  func delete(_ query: [String: Any]) -> OSStatus {
    SecItemDelete(query as CFDictionary)
  }
}

/// Lưu cặp token trong Keychain, chỉ đọc được trên máy này sau lần mở khóa đầu tiên.
final class KeychainTokenStore: TokenStore {
  private let service: String
  private let account: String
  private let api: KeychainItemAPI

  /// Bản Debug (token giả) và Release dùng hai mục Keychain riêng để không lẫn token khi cài đè.
  #if DEBUG
    static let defaultService = "com.tpanh.EnglishUnlocked.auth.debug"
  #else
    static let defaultService = "com.tpanh.EnglishUnlocked.auth"
  #endif

  init(
    service: String = KeychainTokenStore.defaultService, account: String = "tokens",
    api: KeychainItemAPI = SystemKeychainItemAPI()
  ) {
    self.service = service
    self.account = account
    self.api = api
  }

  private var baseQuery: [String: Any] {
    [
      kSecClass as String: kSecClassGenericPassword,
      kSecAttrService as String: service,
      kSecAttrAccount as String: account,
    ]
  }

  func load() throws -> AuthTokens? {
    var query = baseQuery
    query[kSecReturnData as String] = true
    query[kSecMatchLimit as String] = kSecMatchLimitOne
    let (status, item) = api.copyMatching(query)
    switch status {
    case errSecSuccess:
      if let data = item as? Data,
        let tokens = try? JSONDecoder().decode(AuthTokens.self, from: data)
      {
        return tokens
      }
      // Đọc được nhưng dữ liệu hỏng: không bao giờ dùng được nữa, xóa để người học đăng nhập lại.
      // Chỉ xóa ở nhánh này; Keychain đang khóa (errSecInteractionNotAllowed) rơi vào default và không xóa gì.
      let deleteStatus = api.delete(baseQuery)
      guard deleteStatus == errSecSuccess || deleteStatus == errSecItemNotFound else {
        throw KeychainError.unexpectedStatus(deleteStatus)
      }
      return nil
    case errSecItemNotFound:
      return nil
    default:
      throw KeychainError.unexpectedStatus(status)
    }
  }

  func save(_ tokens: AuthTokens) throws {
    let data = try JSONEncoder().encode(tokens)
    let attributes: [String: Any] = [
      kSecValueData as String: data,
      kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
    ]
    let status = api.update(baseQuery, attributes)
    if status == errSecItemNotFound {
      let addStatus = api.add(baseQuery.merging(attributes) { $1 })
      guard addStatus == errSecSuccess else { throw KeychainError.unexpectedStatus(addStatus) }
    } else if status != errSecSuccess {
      throw KeychainError.unexpectedStatus(status)
    }
  }

  func clear() throws {
    let status = api.delete(baseQuery)
    guard status == errSecSuccess || status == errSecItemNotFound else {
      throw KeychainError.unexpectedStatus(status)
    }
  }
}
