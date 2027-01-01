import XCTest

@MainActor
final class TypingReviewUITests: XCTestCase {
  private func answer(_ typed: String) -> XCUIApplication {
    continueAfterFailure = false
    let app = launchLearn(cards: [("apple", "quả táo")])
    let start = app.buttons["Ôn tập"]
    XCTAssertTrue(start.waitForExistence(timeout: 5))
    start.tap()
    XCTAssertTrue(app.staticTexts["quả táo"].waitForExistence(timeout: 5), "Cần hiện nghĩa trước khi gõ")
    XCTAssertFalse(app.staticTexts["apple"].exists)
    let input = app.textFields["Nhập từ tiếng Anh"]
    input.tap()
    input.typeText(typed)
    XCTAssertFalse(app.staticTexts["Đáp án đúng"].exists)
    app.buttons["Kiểm tra"].tap()
    return app
  }

  func testShowMissingLetterSuggestHardAndAllowGood() {
    let app = answer("aple")
    XCTAssertTrue(app.staticTexts["Gần đúng"].waitForExistence(timeout: 5))
    XCTAssertTrue(app.staticTexts["Gợi ý: Nhớ nhưng khó (Hard)"].exists)
    XCTAssertTrue(app.staticTexts["Thiếu chữ p"].waitForExistence(timeout: 5))
    XCTAssertTrue(app.staticTexts["aple"].exists)
    XCTAssertTrue(app.staticTexts["apple"].exists)
    let good = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Good")).firstMatch
    good.tap()
    XCTAssertTrue(app.staticTexts["Đã ôn hết thẻ đến hạn"].waitForExistence(timeout: 5))
  }
}
