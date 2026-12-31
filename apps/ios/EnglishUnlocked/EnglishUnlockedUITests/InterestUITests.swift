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

  @MainActor
  func testSeriousHelpInOneTap() {
    continueAfterFailure = false
    let app = launchLearn()
    let ai = app.buttons["Luyện AI"]
    XCTAssertTrue(ai.waitForExistence(timeout: 10))
    ai.tap()
    let suggestions = app.staticTexts.matching(
      NSPredicate(format: "label CONTAINS[c] %@", "Gợi ý Flex Talk")
    ).firstMatch
    XCTAssertTrue(suggestions.waitForExistence(timeout: 10))
    let serious = app.buttons["Nghiêm túc giúp tôi"]
    XCTAssertTrue(serious.waitForExistence(timeout: 5), "Thiếu nút Nghiêm túc giúp tôi")
    serious.tap()
    XCTAssertTrue(app.staticTexts["Đã tắt đùa trong phiên này."].waitForExistence(timeout: 5))
  }
}
