import XCTest

@MainActor
final class HomeStartUITests: XCTestCase {
  private func openHome() -> XCUIApplication {
    continueAfterFailure = false
    let app = launchLearn()
    app.buttons["Trang chủ"].tap()
    return app
  }

  private func createFirstDeck(_ app: XCUIApplication) {
    let start = app.buttons["Tạo bộ thẻ đầu tiên"]
    XCTAssertTrue(start.waitForExistence(timeout: 10), "Trang chủ cần có lối vào khi chưa có bộ thẻ")
    start.tap()
    let name = app.textFields["Tên bộ thẻ"]
    XCTAssertTrue(name.waitForExistence(timeout: 5), "Một lần chạm phải mở được ô đặt tên")
    name.tap()
    name.typeText("Fruit")
    app.buttons["Lưu bộ thẻ"].tap()
  }

  func testFirstDeckInOneTap() {
    let app = openHome()
    createFirstDeck(app)
    let deck = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Fruit")).firstMatch
    XCTAssertTrue(deck.waitForExistence(timeout: 10))
  }

  func testHomeActionsLeaveReviewScreenInLearnTab() {
    continueAfterFailure = false
    let app = launchLearn()
    let openReview = {
      app.buttons["Ôn tập"].tap()
      XCTAssertTrue(app.buttons["Cài đặt ôn tập"].waitForExistence(timeout: 5))
      app.buttons["Trang chủ"].tap()
    }
    XCTAssertTrue(app.buttons["Ôn tập"].waitForExistence(timeout: 10))
    openReview()
    createFirstDeck(app)
    let deck = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Fruit")).firstMatch
    XCTAssertTrue(deck.waitForExistence(timeout: 10))
    openReview()
    let add = app.buttons["Thêm thẻ"]
    XCTAssertTrue(add.waitForExistence(timeout: 5))
    add.tap()
    XCTAssertTrue(deck.waitForExistence(timeout: 5), "Thêm thẻ phải mở danh sách bộ thẻ, không phải màn ôn tập cũ")
  }

  func testReviewInOneTapAfterAddingCard() {
    continueAfterFailure = false
    let app = launchLearn()
    let create = app.buttons["Tạo bộ thẻ"]
    XCTAssertTrue(create.wait(for: \.isEnabled, toEqual: true, timeout: 10))
    create.tap()
    let name = app.textFields["Tên bộ thẻ"]
    XCTAssertTrue(name.waitForExistence(timeout: 5))
    name.tap()
    name.typeText("Fruit")
    app.buttons["Lưu bộ thẻ"].tap()
    let deck = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Fruit")).firstMatch
    XCTAssertTrue(deck.waitForExistence(timeout: 10))

    app.buttons["Trang chủ"].tap()
    let nothingDue = app.staticTexts["Hiện chưa có thẻ đến hạn. Bạn có thể thêm một từ muốn dùng."]
    XCTAssertTrue(nothingDue.waitForExistence(timeout: 5), "Cần nói rõ khi chưa có thẻ đến hạn")
    app.buttons["Thêm thẻ"].tap()
    XCTAssertTrue(deck.waitForExistence(timeout: 5))
    deck.tap()
    let add = app.buttons["Thêm thẻ"]
    XCTAssertTrue(add.waitForExistence(timeout: 5))
    add.tap()
    XCTAssertTrue(app.buttons["Lưu thẻ"].waitForExistence(timeout: 5))
    for (label, value) in [("Mặt trước", "water"), ("Mặt sau", "nước")] {
      let field = app.textViews[label].exists ? app.textViews[label] : app.textFields[label]
      field.tap()
      field.typeText(value)
    }
    app.buttons["Lưu thẻ"].tap()
    let row = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "water")).firstMatch
    XCTAssertTrue(row.waitForExistence(timeout: 10))

    app.buttons["Trang chủ"].tap()
    let review = app.buttons["Ôn tập"]
    XCTAssertTrue(review.waitForExistence(timeout: 5), "Trang chủ cần cập nhật khi có thẻ đến hạn")
    review.tap()
    XCTAssertTrue(app.buttons["Xem đáp án"].waitForExistence(timeout: 5), "Một lần chạm phải mở được thẻ")
  }
}
