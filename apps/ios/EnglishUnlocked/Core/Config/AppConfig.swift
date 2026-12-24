import Foundation

enum AppConfig {
  /// Backend lấy từ build setting `API_BASE_URL` (qua Info.plist), không chép URL vào code.
  static var apiBaseURL: URL? {
    guard let value = Bundle.main.object(forInfoDictionaryKey: "EUAPIBaseURL") as? String,
      !value.isEmpty
    else { return nil }
    return URL(string: value)
  }
}
