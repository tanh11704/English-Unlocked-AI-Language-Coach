import XCTest

final class InterestUITests: XCTestCase {
  @MainActor
  func testCustomTopicAppearsInFlexTalk() {
    let app = launchLearn()
    app.buttons["Cá nhân"].tap()
    app.buttons["Chủ đề quan tâm"].tap()
    let topic = app.textFields["Chủ đề riêng"]
    XCTAssertTrue(topic.waitForExistence(timeout: 5))
    topic.tap()
    topic.typeText("Cats\n")
    app.buttons["Lưu chủ đề"].tap()
    XCTAssertTrue(app.staticTexts["Đã lưu chủ đề. Xem gợi ý trong Luyện AI."].waitForExistence(timeout: 5))
    app.buttons["Luyện AI"].tap()
    XCTAssertTrue(app.staticTexts["Cats"].waitForExistence(timeout: 5))
  }
}
