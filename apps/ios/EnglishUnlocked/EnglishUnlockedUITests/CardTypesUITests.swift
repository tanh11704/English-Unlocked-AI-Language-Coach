import XCTest

final class CardTypesUITests: XCTestCase {
  @MainActor
  private func openCardEditor() -> XCUIApplication {
    continueAfterFailure = false
    let app = XCUIApplication()
    app.launchArguments = ["-AppleLanguages", "(vi)", "-AppleLocale", "vi_VN"]
    app.launch()
    let learn = app.tabBars.buttons["Học"]
    if !learn.waitForExistence(timeout: 3) {
      let email = app.textFields.firstMatch
      XCTAssertTrue(email.waitForExistence(timeout: 8))
      email.tap()
      email.typeText("an@example.com")
      let password = app.secureTextFields.firstMatch
      password.tap()
      password.typeText("mat-khau-dung\n")
    }
    XCTAssertTrue(learn.waitForExistence(timeout: 10))
    learn.tap()
    let create = app.buttons["Tạo bộ thẻ"]
    XCTAssertTrue(create.waitForExistence(timeout: 5))
    create.tap()
    let name = app.textFields["Tên bộ thẻ"]
    XCTAssertTrue(name.waitForExistence(timeout: 5))
    name.tap()
    name.typeText("Drinks")
    app.buttons["Lưu bộ thẻ"].tap()
    let deck = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Drinks")).firstMatch
    XCTAssertTrue(deck.waitForExistence(timeout: 5))
    deck.tap()
    let add = app.buttons["Thêm thẻ"]
    XCTAssertTrue(add.waitForExistence(timeout: 5))
    add.tap()
    XCTAssertTrue(app.buttons["Lưu thẻ"].waitForExistence(timeout: 5))
    return app
  }

  @MainActor
  private func fillCard(_ app: XCUIApplication) {
    for (label, value) in [("Mặt trước", "water"), ("Mặt sau", "nước")] {
      let field = app.textViews[label].exists ? app.textViews[label] : app.textFields[label]
      field.tap()
      field.typeText(value)
    }
  }

  @MainActor
  func testCreateOnlyListeningAndSpeaking() {
    let app = openCardEditor()
    let meaning = app.switches["Nghĩa từ"]
    XCTAssertTrue(meaning.waitForExistence(timeout: 5), "Cần chọn được loại thẻ Nghĩa từ")
    XCTAssertEqual(meaning.value as? String, "1")
    app.switches["Nghe"].tap()
    app.switches["Nói"].tap()
    meaning.tap()
    fillCard(app)
    app.buttons["Lưu thẻ"].tap()
    XCTAssertTrue(app.buttons["Thêm thẻ"].waitForExistence(timeout: 5))
    for label in ["Nghe", "Nói"] {
      let row = app.buttons.matching(NSPredicate(format: "label CONTAINS %@ AND label CONTAINS %@", label, "water"))
      XCTAssertTrue(row.firstMatch.waitForExistence(timeout: 5))
    }
    XCTAssertEqual(app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "water")).count, 2)
  }

  @MainActor
  func testClozeNeedsExampleBeforeSavingGroup() {
    let app = openCardEditor()
    let cloze = app.switches["Điền từ"]
    XCTAssertTrue(cloze.waitForExistence(timeout: 5), "Cần chọn được loại thẻ Điền từ")
    cloze.tap()
    fillCard(app)
    app.buttons["Lưu thẻ"].tap()
    let warning = app.staticTexts.matching(
      NSPredicate(format: "label CONTAINS[c] %@ AND label !=[c] %@", "câu ví dụ", "Câu ví dụ")
    ).firstMatch
    XCTAssertTrue(warning.waitForExistence(timeout: 5))
    XCTAssertTrue(app.buttons["Lưu thẻ"].exists)
  }
}
