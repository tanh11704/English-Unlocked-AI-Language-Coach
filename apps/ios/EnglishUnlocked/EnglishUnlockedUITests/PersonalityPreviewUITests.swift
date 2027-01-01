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
    let styles = [
      "Người hướng dẫn thân thiện", "Bạn hay cà khịa", "Lập trình viên kỳ cựu",
      "Giáo viên nghiêm khắc", "Nhà tuyển dụng", "Trưởng nhóm kỹ thuật",
      "Bạn đồng hành thoải mái", "Giám khảo IELTS",
    ]
    let levels = ["0 · Không đùa", "1 · Cà khịa nhẹ", "2 · Cà khịa nhiều hơn (Roast)", "3 · Tối đa"]
    func choose(_ name: String, from picker: XCUIElement, options: [String]) {
      picker.tap()
      XCTAssertTrue(app.buttons[name].waitForExistence(timeout: 5), name)
      for option in options { XCTAssertTrue(app.buttons[option].exists, "Thiếu lựa chọn \(option)") }
      app.buttons[name].tap()
    }
    func shows(_ text: String) {
      let updated = expectation(for: NSPredicate(format: "label == %@", text), evaluatedWith: explanation)
      XCTAssertEqual(XCTWaiter().wait(for: [updated], timeout: 10), .completed, "Cần hiện: \(text)")
      XCTAssertTrue(sample.exists)
      XCTAssertTrue(reply.exists)
    }

    // Đủ 32 tổ hợp được kiểm tra nhanh ở LearnerDraftTests. Ở đây chỉ cần biết hai ô chọn đổi được phần xem trước.
    let friend = "“Yesterday” chuẩn rồi. Giờ cho “go” về quá khứ thành “went” nhé."
    choose("Bạn hay cà khịa", from: style, options: styles)
    shows(friend + "\n“Go” hơi trễ hẹn với hôm qua rồi.")
    choose("3 · Tối đa", from: level, options: levels)
    shows(friend + "\n“Go” đặt vé về hôm qua mà leo nhầm tàu tới ngày mai!")
    choose("Nhà tuyển dụng", from: style, options: [])
    shows("Bạn đã nêu rõ thời gian. Khi kể việc hôm qua, hãy dùng “went” thay cho “go”.")
  }
}
