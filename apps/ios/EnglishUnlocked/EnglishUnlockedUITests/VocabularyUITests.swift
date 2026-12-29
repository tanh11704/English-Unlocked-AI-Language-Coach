import XCTest

final class VocabularyUITests: XCTestCase {
  @MainActor
  func testCreateDeckFromLearn() throws {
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
    XCTAssertTrue(learn.waitForExistence(timeout: 10), "Cần đăng nhập trước khi mở tab Học")
    learn.tap()
    let create = app.buttons["Tạo bộ thẻ"]
    XCTAssertTrue(create.waitForExistence(timeout: 5), "Tab Học cần có nút Tạo bộ thẻ")
    create.tap()
    let name = app.textFields["Tên bộ thẻ"]
    XCTAssertTrue(name.waitForExistence(timeout: 3))
    name.tap()
    let title = "Đồ uống " + UUID().uuidString.prefix(6)
    name.typeText(title)
    app.buttons["Lưu bộ thẻ"].tap()
    XCTAssertTrue(app.staticTexts[title].waitForExistence(timeout: 5) || app.buttons[title].exists)
  }
}
