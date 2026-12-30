import XCTest

@testable import EnglishUnlocked

final class TypingAnswerTests: XCTestCase {
  func testSpellingAndChangedRange() {
    let cases: [(String, String, TypingAnswer.Result, String, String)] = [
      (" Apple ", "apple", .exact, "", ""),
      ("aple", "apple", .near, "", "p"),
      ("applee", "apple", .near, "e", ""),
      ("appla", "apple", .near, "a", "e"),
      ("bok", "book", .incorrect, "", "o"),
      ("appel", "apple", .incorrect, "el", "le"),
    ]
    for (typed, lemma, result, removed, added) in cases {
      let answer = TypingAnswer(typed, expected: lemma)
      XCTAssertEqual(answer.result, result, typed)
      XCTAssertEqual(answer.removed, removed, typed)
      XCTAssertEqual(answer.added, added, typed)
    }
  }
}
