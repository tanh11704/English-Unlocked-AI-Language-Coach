import XCTest

@MainActor
final class TypingReviewUITests: XCTestCase {
  private func answer(_ typed: String) -> XCUIApplication {
    continueAfterFailure = false
    let app = launchLearn()
    let create = app.buttons["Tạo bộ thẻ"]
    XCTAssertTrue(create.waitForExistence(timeout: 10))
    XCTAssertTrue(create.wait(for: \.isEnabled, toEqual: true, timeout: 10))
    create.tap()
    let name = app.textFields["Tên bộ thẻ"]
    XCTAssertTrue(name.waitForExistence(timeout: 5))
    name.tap()
    name.typeText("Fruit")
    app.buttons["Lưu bộ thẻ"].tap()
    let deck = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Fruit")).firstMatch
    XCTAssertTrue(deck.waitForExistence(timeout: 10))
    deck.tap()
    let add = app.buttons["Thêm thẻ"]
    XCTAssertTrue(add.waitForExistence(timeout: 5))
    add.tap()
    XCTAssertTrue(app.buttons["Lưu thẻ"].waitForExistence(timeout: 5))
    for (label, value) in [("Mặt trước", "apple"), ("Mặt sau", "noun"), ("Nghĩa tiếng Việt", "quả táo")] {
      if !app.textViews[label].exists && !app.textFields[label].exists { app.swipeUp() }
      let field = app.textViews[label].exists ? app.textViews[label] : app.textFields[label]
      XCTAssertTrue(field.waitForExistence(timeout: 5), label)
      field.tap()
      field.typeText(value)
    }
    app.buttons["Lưu thẻ"].tap()
    let card = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "apple")).firstMatch
    XCTAssertTrue(card.waitForExistence(timeout: 10))
    // Xcode 27.2 on CI does not always expose the system back button to XCTest.
    let edge = app.coordinate(withNormalizedOffset: CGVector(dx: 0.02, dy: 0.5))
    let across = app.coordinate(withNormalizedOffset: CGVector(dx: 0.8, dy: 0.5))
    edge.press(forDuration: 0.05, thenDragTo: across)
    XCTAssertTrue(create.waitForExistence(timeout: 10))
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

  func testAC1SuggestHardAndAllowGood() {
    let app = answer("aple")
    XCTAssertTrue(app.staticTexts["Gần đúng"].waitForExistence(timeout: 5))
    XCTAssertTrue(app.staticTexts["Gợi ý: Nhớ nhưng khó (Hard)"].exists)
    let good = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Good")).firstMatch
    good.tap()
    XCTAssertTrue(app.staticTexts["Đã ôn hết thẻ đến hạn"].waitForExistence(timeout: 5))
  }

  func testAC2ShowMissingLetterAfterSubmission() {
    let app = answer("aple")
    XCTAssertTrue(app.staticTexts["Thiếu chữ p"].waitForExistence(timeout: 5))
    XCTAssertTrue(app.staticTexts["aple"].exists)
    XCTAssertTrue(app.staticTexts["apple"].exists)
  }
}
