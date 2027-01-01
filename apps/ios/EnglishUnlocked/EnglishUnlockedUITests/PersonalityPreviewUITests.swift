import XCTest

final class PersonalityPreviewUITests: XCTestCase {
  @MainActor
  func testPreviewLabelsSentences() {
    continueAfterFailure = false
    let app = launchLearn()
    app.buttons["Cá nhân"].tap()
    app.buttons["Hồ sơ học tập"].tap()
    let sample = app.staticTexts["Câu mẫu cần sửa"]
    for _ in 0..<3 where !sample.exists { app.swipeUp() }
    XCTAssertTrue(app.staticTexts["Yesterday I go to work."].waitForExistence(timeout: 5))
    XCTAssertTrue(sample.exists, "Cần phân biệt câu sai với câu đúng")
    XCTAssertTrue(app.staticTexts["Câu đã sửa"].exists)
  }

  @MainActor
  func testPreviewChangesBeforeSaving() {
    continueAfterFailure = false
    let app = launchLearn()
    app.buttons["Cá nhân"].tap()
    app.buttons["Hồ sơ học tập"].tap()
    let style = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "Phong cách hướng dẫn")).firstMatch
    let level = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "Mức đùa khi sửa lỗi")).firstMatch
    XCTAssertTrue(style.waitForExistence(timeout: 5))
    XCTAssertTrue(level.waitForExistence(timeout: 5))
    if !level.isHittable { app.swipeUp() }

    let sample = app.staticTexts.matching(
      NSPredicate(format: "label CONTAINS %@", "Yesterday I go to work.")
    ).firstMatch
    let reply = app.staticTexts.matching(
      NSPredicate(format: "label == %@", "Yesterday I went to work.")
    ).firstMatch
    XCTAssertTrue(sample.waitForExistence(timeout: 5), "Thiếu câu mẫu Yesterday I go to work.")
    XCTAssertTrue(reply.waitForExistence(timeout: 5), "Câu sửa cần là phần tử riêng để đọc bằng giọng Anh")
    let explanation = app.staticTexts["preview.feedback"]
    XCTAssertTrue(explanation.waitForExistence(timeout: 5))
    let jokes = [
      "“Go” hơi trễ hẹn với hôm qua rồi.",
      "“Go” vẫn đang tải bản cập nhật của hôm qua!",
      "“Go” đặt vé về hôm qua mà leo nhầm tàu tới ngày mai!",
    ]
    let styles = [
      "Người hướng dẫn thân thiện", "Bạn hay cà khịa", "Lập trình viên kỳ cựu",
      "Giáo viên nghiêm khắc", "Nhà tuyển dụng", "Trưởng nhóm kỹ thuật",
      "Bạn đồng hành thoải mái", "Giám khảo IELTS",
    ]
    let levels = ["0 · Không đùa", "1 · Cà khịa nhẹ", "2 · Cà khịa nhiều hơn (Roast)", "3 · Tối đa"]
    var seriousReplies = Set<String>()
    for name in styles {
      let alwaysSerious = name == "Nhà tuyển dụng" || name == "Giám khảo IELTS"
      style.tap()
      app.buttons[name].tap()
      var replies = Set<String>()
      for (index, choice) in levels.enumerated() {
        level.tap()
        app.buttons[choice].tap()
        XCTAssertTrue(sample.exists)
        XCTAssertTrue(reply.waitForExistence(timeout: 3))
        let feedback = explanation.label
        for (jokeIndex, joke) in jokes.enumerated() {
          XCTAssertEqual(feedback.contains(joke), !alwaysSerious && jokeIndex + 1 == index, "\(name) \(choice)")
        }
        replies.insert(feedback)
        if index == 0 { seriousReplies.insert(feedback) }
      }
      XCTAssertEqual(replies.count, alwaysSerious ? 1 : 4, name)
    }
    XCTAssertEqual(seriousReplies.count, 8)
  }
}
