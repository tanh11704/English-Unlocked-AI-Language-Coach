import XCTest

final class ReviewSettingsUITests: XCTestCase {
  @MainActor
  func testRetentionPersists() {
    continueAfterFailure = false
    let app = launchLearn()
    let review = app.buttons["Ôn tập"]
    XCTAssertTrue(review.waitForExistence(timeout: 10))
    review.tap()
    let settings = app.buttons["Cài đặt ôn tập"]
    XCTAssertTrue(settings.waitForExistence(timeout: 10), "Cần chỉnh mục tiêu ghi nhớ từ màn hình ôn tập")
    settings.tap()

    let target = app.buttons.matching(
      NSPredicate(format: "label CONTAINS %@", "Mục tiêu ghi nhớ")
    ).firstMatch
    XCTAssertTrue(target.waitForExistence(timeout: 5))
    func shows(_ percentage: String) -> Bool {
      target.label.contains(percentage) || (target.value as? String)?.contains(percentage) == true
    }
    XCTAssertTrue(shows("90%"))
    for percent in ["80%", "97%"] {
      target.tap()
      let option = app.buttons[percent]
      XCTAssertTrue(option.waitForExistence(timeout: 5))
      option.tap()
      app.buttons["Lưu"].tap()
      XCTAssertTrue(settings.waitForExistence(timeout: 5))
      settings.tap()
      XCTAssertTrue(target.waitForExistence(timeout: 5))
      XCTAssertTrue(shows(percent), "Mở lại phải giữ lựa chọn \(percent)")
    }
  }
}
