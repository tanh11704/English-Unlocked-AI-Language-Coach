import XCTest

final class ReviewUITests: XCTestCase {
  @MainActor
  func testRecallBeforeRating() {
    continueAfterFailure = false
    let app = launchLearn()
    let create = app.buttons["Tạo bộ thẻ"]
    XCTAssertTrue(create.waitForExistence(timeout: 10))
    XCTAssertTrue(create.wait(for: \.isEnabled, toEqual: true, timeout: 10))
    create.tap()
    let name = app.textFields["Tên bộ thẻ"]
    XCTAssertTrue(name.waitForExistence(timeout: 5))
    name.tap()
    name.typeText("Drinks")
    app.buttons["Lưu bộ thẻ"].tap()
    let deck = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Drinks")).firstMatch
    XCTAssertTrue(deck.waitForExistence(timeout: 10))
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
    let water = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "water")).firstMatch
    XCTAssertTrue(water.waitForExistence(timeout: 10))
    let backButton = app.navigationBars.buttons.firstMatch
    let backAny = app.navigationBars.descendants(matching: .any)
      .matching(NSPredicate(format: "identifier == %@ OR label == %@", "BackButton", "Học"))
      .firstMatch
    if backButton.waitForExistence(timeout: 3) {
      backButton.tap()
    } else if backAny.waitForExistence(timeout: 5) {
      backAny.tap()
    } else {
      let edge = app.coordinate(withNormalizedOffset: CGVector(dx: 0.02, dy: 0.5))
      let across = app.coordinate(withNormalizedOffset: CGVector(dx: 0.8, dy: 0.5))
      edge.press(forDuration: 0.05, thenDragTo: across)
    }
    XCTAssertTrue(create.waitForExistence(timeout: 10))

    let start = app.buttons["Ôn tập"]
    XCTAssertTrue(start.waitForExistence(timeout: 5), "Tab Học cần cho phép ôn thẻ vừa tạo")
    start.tap()
    XCTAssertTrue(app.staticTexts["water"].waitForExistence(timeout: 5))
    XCTAssertFalse(app.staticTexts["nước"].exists)
    let ratings = ["Again", "Hard", "Good", "Easy"]
    func button(_ rating: String) -> XCUIElement {
      app.buttons.matching(NSPredicate(format: "label CONTAINS %@", rating)).firstMatch
    }
    for rating in ratings { XCTAssertFalse(button(rating).exists) }
    app.buttons["Xem đáp án"].tap()
    XCTAssertTrue(app.staticTexts["nước"].waitForExistence(timeout: 5))
    for (rating, interval) in zip(ratings, ["1 phút", "5 phút 30 giây", "10 phút", "ngày"]) {
      XCTAssertTrue(button(rating).label.contains(interval))
    }
    button("Good").tap()
    XCTAssertTrue(app.staticTexts["Đã ôn hết thẻ đến hạn"].waitForExistence(timeout: 5))
  }
}
