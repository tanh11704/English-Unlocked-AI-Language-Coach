import UIKit
import XCTest

@testable import EnglishUnlocked

/// S3 (/verify EUALC-123): câu mẫu là nội dung tiếng Anh, VoiceOver phải đọc giọng tiếng Anh.
final class MicCheckContentTests: XCTestCase {
  func test_samplePrompt_staysEnglish_withBlankForName() {
    XCTAssertEqual(MicCheckContent.samplePrompt, "Hello, my name is …")
  }

  func test_spokenPrompt_hasNoEllipsis_andIsMarkedEnglish() {
    let label = MicCheckContent.samplePromptAccessibilityLabel
    XCTAssertEqual(label.string, "Hello, my name is")
    XCTAssertEqual(MicCheckContent.speechLanguage, "en-US")
    let language =
      label.attribute(.accessibilitySpeechLanguage, at: 0, effectiveRange: nil) as? String
    XCTAssertEqual(language, "en-US")
  }

  func test_samplePrompt_isNotInStringCatalog() throws {
    let url = URL(fileURLWithPath: #filePath)
      .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
      .appendingPathComponent("App/Localizable.xcstrings")
    let text = try String(contentsOf: url, encoding: .utf8)
    XCTAssertFalse(text.contains("Hello, my name is"))
    XCTAssertTrue(text.contains("micCheck.blankHintSpoken"), "thiếu nhãn VoiceOver cho blankHint")
  }
}
