import XCTest

@testable import EnglishUnlocked

/// Hai ngôn ngữ giao diện phải có cùng tập key và đều đã dịch.
final class StringCatalogTests: XCTestCase {
  private static let appDirectory = URL(fileURLWithPath: #filePath)
    .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
    .appendingPathComponent("App")

  private static let requiredKeys = [
    "nav.home", "nav.learn", "nav.ai", "nav.progress", "nav.profile",
    "comingSoon.title", "comingSoon.home", "comingSoon.learn", "comingSoon.ai",
    "comingSoon.progress",
    "comingSoon.profile", "comingSoon.micCheck",
    "login.title", "login.email", "login.password", "login.submit", "login.invalidCredentials",
    "login.showPassword", "login.hidePassword",
    "errors.sessionExpired", "errors.network", "errors.offline", "errors.generic",
    "profile.signOut", "debug.banner",
    "micCheck.title", "micCheck.intro", "micCheck.allow", "micCheck.requesting",
    "micCheck.deniedTitle",
    "micCheck.deniedBody", "micCheck.openSettings", "micCheck.retry", "micCheck.busyTitle",
    "micCheck.busyBody",
    "micCheck.instruction", "micCheck.blankHint", "micCheck.anyLanguage", "micCheck.start",
    "micCheck.recording",
    "micCheck.stop", "micCheck.autoStopped", "micCheck.stopped", "micCheck.interrupted",
    "micCheck.play",
    "micCheck.again", "micCheck.delete", "micCheck.localOnly", "micCheck.deleted",
    "micCheck.recordingStarted", "micCheck.inputLost", "micCheck.blankHintSpoken",
    "auth.storageUnavailableTitle", "auth.storageUnavailableBody", "auth.retry",
    "profile.signOutFailed", "micCheck.playbackStopped", "auth.retryFailed",
  ]

  private func catalog(_ name: String) throws -> [String: Any] {
    let url = Self.appDirectory.appendingPathComponent(name)
    let data = try Data(contentsOf: url)
    return try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
  }

  private func assertTranslated(_ name: String, keys required: [String]) throws {
    let json = try catalog(name)
    XCTAssertEqual(json["sourceLanguage"] as? String, "vi", name)
    let strings = try XCTUnwrap(json["strings"] as? [String: [String: Any]])
    XCTAssertEqual(Set(required).subtracting(strings.keys), [], "\(name) thiếu key")
    for (key, entry) in strings {
      let localizations = entry["localizations"] as? [String: [String: Any]] ?? [:]
      for language in ["vi", "en"] {
        let unit = localizations[language]?["stringUnit"] as? [String: Any]
        XCTAssertEqual(unit?["state"] as? String, "translated", "\(name) \(key) [\(language)]")
        XCTAssertFalse(
          (unit?["value"] as? String ?? "").isEmpty, "\(name) \(key) [\(language)] rỗng")
      }
    }
  }

  func test_localizable_viAndEn_haveSameTranslatedKeys() throws {
    try assertTranslated("Localizable.xcstrings", keys: Self.requiredKeys)
  }

  /// App chạy cả iPad; màn này còn hiện khi cài lại app mà chưa xóa được token cũ, nên không được hứa
  /// "vẫn đang đăng nhập" (/verify EUALC-123 lần 4, english-teacher).
  func test_storageUnavailableScreen_isDeviceNeutral_andDoesNotPromiseLoggedIn() throws {
    let strings = try XCTUnwrap(
      try catalog("Localizable.xcstrings")["strings"] as? [String: [String: Any]])
    for key in ["auth.storageUnavailableTitle", "auth.storageUnavailableBody", "auth.retryFailed"] {
      for language in ["vi", "en"] {
        let localizations = strings[key]?["localizations"] as? [String: [String: Any]]
        let unit = localizations?[language]?["stringUnit"] as? [String: Any]
        let value = try XCTUnwrap(unit?["value"] as? String, "\(key) [\(language)]")
        XCTAssertFalse(value.contains("iPhone"), "\(key) [\(language)]: \(value)")
        XCTAssertFalse(
          value.lowercased().contains("still logged in"), "\(key) [\(language)]: \(value)")
        XCTAssertFalse(value.contains("vẫn đang đăng nhập"), "\(key) [\(language)]: \(value)")
      }
    }
  }

  /// /verify EUALC-123 lần 5, P6 (english-teacher duyệt): app chạy cả iPhone và iPad, không chuỗi nào nhắc tên
  /// thiết bị. "phone" xét theo ranh giới từ để không bắt nhầm "microphone", "headphones".
  func test_allStrings_areDeviceNeutral() throws {
    let deviceWord = try NSRegularExpression(
      pattern: #"\biphone|\bipad|\bphones?\b|điện thoại"#, options: [.caseInsensitive])
    for file in ["Localizable.xcstrings", "InfoPlist.xcstrings"] {
      let strings = try XCTUnwrap(try catalog(file)["strings"] as? [String: [String: Any]])
      for (key, entry) in strings {
        let localizations = entry["localizations"] as? [String: [String: Any]] ?? [:]
        for (language, localization) in localizations {
          let value = (localization["stringUnit"] as? [String: Any])?["value"] as? String ?? ""
          let range = NSRange(value.startIndex..., in: value)
          XCTAssertNil(
            deviceWord.firstMatch(in: value, range: range), "\(file) \(key) [\(language)]: \(value)"
          )
        }
      }
    }
  }

  /// Câu dừng ghi gọi đúng nhãn nút Ghi lại và nói rõ chưa lưu gì; câu xin quyền gọi đúng nút Cho phép của hệ thống.
  func test_micCheckStopMessages_nameRealButton_andSayNothingSaved() throws {
    let json = try catalog("Localizable.xcstrings")
    for (language, nothingSaved, allow) in [
      ("vi", "chưa được lưu", "Chạm Cho phép"), ("en", "Nothing was saved", "Tap Allow"),
    ] {
      let again = try XCTUnwrap(value(json, "micCheck.again", language))
      for key in ["micCheck.interrupted", "micCheck.inputLost"] {
        let text = try XCTUnwrap(value(json, key, language), "\(key) [\(language)]")
        XCTAssertTrue(
          text.contains(again), "\(key) [\(language)] phải nhắc nút \"\(again)\": \(text)")
        XCTAssertTrue(text.contains(nothingSaved), "\(key) [\(language)]: \(text)")
      }
      let requesting = try XCTUnwrap(value(json, "micCheck.requesting", language))
      XCTAssertTrue(requesting.hasPrefix(allow), "micCheck.requesting [\(language)]: \(requesting)")
    }
  }

  func test_infoPlist_microphonePurpose_isTranslated() throws {
    try assertTranslated("InfoPlist.xcstrings", keys: ["NSMicrophoneUsageDescription"])
  }

  private func value(_ json: [String: Any], _ key: String, _ language: String) -> String? {
    let strings = json["strings"] as? [String: [String: Any]]
    let localizations = strings?[key]?["localizations"] as? [String: [String: Any]]
    return (localizations?[language]?["stringUnit"] as? [String: Any])?["value"] as? String
  }

  func test_placeholders_matchBetweenViAndEn() throws {
    let json = try catalog("Localizable.xcstrings")
    for (key, placeholders) in [
      ("micCheck.recording", ["%1$@", "%2$@"]), ("micCheck.autoStopped", ["%lld"]),
    ] {
      for language in ["vi", "en"] {
        let text = try XCTUnwrap(value(json, key, language), "\(key) [\(language)]")
        for placeholder in placeholders {
          XCTAssertTrue(text.contains(placeholder), "\(key) [\(language)] thiếu \(placeholder)")
        }
      }
    }
  }

  /// Người dùng chọn tiếng Anh Mỹ cho app (/verify EUALC-123 lần 2).
  func test_english_usesAmericanSpelling() throws {
    for name in ["Localizable.xcstrings", "InfoPlist.xcstrings"] {
      let json = try catalog(name)
      let strings = try XCTUnwrap(json["strings"] as? [String: Any])
      for key in strings.keys {
        let text = value(json, key, "en") ?? ""
        for british in ["practis", "mobile data", "colour", "centre"] {
          XCTAssertFalse(text.contains(british), "\(name) \(key) dùng \"\(british)\"")
        }
      }
    }
  }

  func test_appBundle_resolvesEnglishAndVietnamese() throws {
    for (language, expected) in [("en", "Log in"), ("vi", "Đăng nhập")] {
      let path = try XCTUnwrap(
        Bundle.main.path(forResource: language, ofType: "lproj"), "thiếu \(language).lproj")
      let bundle = try XCTUnwrap(Bundle(path: path))
      XCTAssertEqual(
        bundle.localizedString(forKey: "login.title", value: nil, table: nil), expected)
    }
  }
}
