import XCTest

@MainActor
final class ReviewFlowUITests: XCTestCase {
  private let words = ["quả táo": "apple", "quyển sách": "book"]

  private func openReview(_ meanings: [String]) -> XCUIApplication {
    continueAfterFailure = false
    let app = launchLearn(cards: meanings.map { (words[$0]!, $0) })
    let start = app.buttons["Ôn tập"]
    XCTAssertTrue(start.waitForExistence(timeout: 10))
    start.tap()
    return app
  }

  private func rating(_ app: XCUIApplication, _ name: String) -> XCUIElement {
    app.buttons.matching(NSPredicate(format: "label CONTAINS %@", name)).firstMatch
  }

  private func input(_ app: XCUIApplication) -> XCUIElement {
    app.textFields["Nhập từ tiếng Anh"]
  }

  private func assertFocused(_ field: XCUIElement, _ message: String) {
    XCTAssertTrue(field.waitForExistence(timeout: 5))
    let focused = expectation(for: NSPredicate(format: "hasKeyboardFocus == true"), evaluatedWith: field)
    // Máy CI có lúc mất hơn 4 giây cho một lần đọc trạng thái.
    XCTAssertEqual(XCTWaiter().wait(for: [focused], timeout: 20), .completed, message)
  }

  private func answerCurrentCard(_ app: XCUIApplication) {
    let field = input(app)
    XCTAssertTrue(field.waitForExistence(timeout: 5))
    field.tap()
    field.typeText("apple")
    app.buttons["Kiểm tra"].tap()
    XCTAssertTrue(rating(app, "Good").waitForExistence(timeout: 5))
    rating(app, "Good").tap()
  }

  func testSkipShowsAnswerAndOnlyAgain() {
    let app = openReview(["quả táo"])
    XCTAssertTrue(app.staticTexts["quả táo"].waitForExistence(timeout: 5))
    let skip = app.buttons["Chưa nhớ, xem đáp án"]
    XCTAssertTrue(skip.waitForExistence(timeout: 5), "Cần xem được đáp án khi ô còn trống")
    skip.tap()
    XCTAssertTrue(app.staticTexts["apple"].waitForExistence(timeout: 5))
    XCTAssertTrue(app.staticTexts["Không sao. Đọc đáp án rồi ôn lại từ này sau nhé."].exists)
    XCTAssertFalse(input(app).exists)
    XCTAssertTrue(rating(app, "Again").exists)
    for name in ["Hard", "Good", "Easy"] { XCTAssertFalse(rating(app, name).exists) }
    rating(app, "Again").tap()
    XCTAssertTrue(app.staticTexts["Đã ôn hết thẻ đến hạn"].waitForExistence(timeout: 5))
  }

  func testInputIsFocusedOnEveryCard() {
    let app = openReview(["quả táo", "quyển sách"])
    assertFocused(input(app), "Thẻ đầu cần sẵn sàng để gõ")
    answerCurrentCard(app)
    assertFocused(input(app), "Thẻ kế tiếp cần sẵn sàng để gõ")
  }

  func testKeyboardDoesNotCoverActions() {
    let app = openReview(["quả táo"])
    assertFocused(input(app), "Bàn phím cần mở sẵn")
    let keyboard = app.keyboards.firstMatch
    XCTAssertTrue(keyboard.waitForExistence(timeout: 5))
    XCTAssertTrue(app.staticTexts["quả táo"].isHittable)
    for name in ["Kiểm tra", "Chưa nhớ, xem đáp án"] {
      XCTAssertLessThanOrEqual(app.buttons[name].frame.maxY, keyboard.frame.minY, "Bàn phím che \(name)")
    }
  }

  func testProgressAndNextStep() {
    let app = openReview(["quả táo", "quyển sách"])
    XCTAssertTrue(app.staticTexts["Thẻ 1/2"].waitForExistence(timeout: 5), "Cần biết còn bao nhiêu thẻ")
    answerCurrentCard(app)
    XCTAssertTrue(app.staticTexts["Thẻ 2/2"].waitForExistence(timeout: 5))
    answerCurrentCard(app)
    XCTAssertTrue(app.staticTexts["Đã ôn hết thẻ đến hạn"].waitForExistence(timeout: 5))
    XCTAssertTrue(app.staticTexts["Thử nói một câu với một từ vừa ôn nhé."].exists)
  }

  func testOpenedWithoutDueCards() {
    let app = openReview([])
    XCTAssertTrue(app.staticTexts["Hiện chưa có thẻ đến hạn."].waitForExistence(timeout: 5))
    XCTAssertFalse(app.staticTexts["Đã ôn hết thẻ đến hạn"].exists)
  }
}
