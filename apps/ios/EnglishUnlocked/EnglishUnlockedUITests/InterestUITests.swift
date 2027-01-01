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
  private func openAi() -> XCUIApplication {
    continueAfterFailure = false
    let app = launchLearn()
    let ai = app.buttons["Luyện AI"]
    XCTAssertTrue(ai.waitForExistence(timeout: 10))
    ai.tap()
    let suggestions = app.staticTexts.matching(
      NSPredicate(format: "label CONTAINS[c] %@", "Gợi ý Flex Talk")
    ).firstMatch
    XCTAssertTrue(suggestions.waitForExistence(timeout: 10))
    return app
  }

  /// PER-03 quay lại cùng màn trò chuyện (EUALC-36).
  @MainActor
  func testSeriousHelpIsHiddenUntilChatExists() {
    let app = openAi()
    XCTAssertFalse(app.buttons["Nghiêm túc giúp tôi"].exists, "Chưa có trò chuyện thì nút này không có tác dụng")
  }

  @MainActor
  func testChooseTopicsInOneTap() {
    let app = openAi()
    let note = "Trò chuyện với AI sắp có. Bây giờ, hãy chọn một chủ đề và tự nói thử 1–2 câu."
    XCTAssertTrue(app.staticTexts[note].waitForExistence(timeout: 5), "Cần nói rõ trò chuyện sắp có")
    app.buttons["Chọn chủ đề"].tap()
    XCTAssertTrue(app.textFields["Chủ đề riêng"].waitForExistence(timeout: 5))
  }
}
