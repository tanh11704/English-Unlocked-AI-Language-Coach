import XCTest

final class VocabularyUITests: XCTestCase {
  @MainActor
  func testCreateDeckFromLearn() throws {
    continueAfterFailure = false
    let app = launchLearn()
    let create = app.buttons["Tạo bộ thẻ"]
    XCTAssertTrue(create.waitForExistence(timeout: 5), "Tab Học cần có nút Tạo bộ thẻ")
    XCTAssertTrue(create.wait(for: \.isEnabled, toEqual: true, timeout: 10))
    XCTAssertTrue(create.wait(for: \.isHittable, toEqual: true, timeout: 10))
    create.tap()
    let name = app.textFields["Tên bộ thẻ"]
    XCTAssertTrue(name.waitForExistence(timeout: 3))
    XCTAssertTrue(name.wait(for: \.isHittable, toEqual: true, timeout: 10))
    name.tap()
    let title = "Đồ uống " + UUID().uuidString.prefix(6)
    name.typeText(title)
    app.buttons["Lưu bộ thẻ"].tap()
    XCTAssertTrue(app.staticTexts[title].waitForExistence(timeout: 5) || app.buttons[title].exists)
  }
}
