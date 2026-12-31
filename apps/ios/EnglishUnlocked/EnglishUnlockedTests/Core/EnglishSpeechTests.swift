import UIKit
import XCTest

@testable import EnglishUnlocked

final class EnglishSpeechTests: XCTestCase {
  func test_label_marksWholeSentenceAsEnglish() {
    let sentence = "Yesterday I went to work."
    let label = EnglishSpeech.label(sentence)
    var range = NSRange()
    let language = label.attribute(.accessibilitySpeechLanguage, at: 0, effectiveRange: &range) as? String

    XCTAssertEqual(label.string, sentence)
    XCTAssertEqual(language, "en-US")
    XCTAssertEqual(range, NSRange(location: 0, length: label.length))
  }
}
