import XCTest

extension XCTestCase {
  /// The simulator may keep the previous Debug session in Keychain across launches.
  @MainActor
  func launchLearn() -> XCUIApplication {
    let app = XCUIApplication()
    let credential = UUID().uuidString
    app.launchEnvironment["EUALC_UI_TEST_PASSWORD"] = credential
    app.launchArguments = ["-AppleLanguages", "(vi)", "-AppleLocale", "vi_VN"]
    app.launch()

    // TabView can expose the tab button outside a tab bar on newer iOS layouts.
    let learn = app.buttons["Học"]
    let email = app.textFields["Email"]
    if !learn.exists && email.waitForExistence(timeout: 8) {
      email.tap()
      email.typeText("an@example.com")
      let password = app.secureTextFields["Mật khẩu"]
      XCTAssertTrue(password.waitForExistence(timeout: 5))
      password.tap()
      password.typeText(credential + "\n")
    }
    XCTAssertTrue(learn.waitForExistence(timeout: 10), "Cần đăng nhập trước khi mở tab Học")
    // A fresh simulator can ask to save the temporary login before allowing tab taps.
    if !learn.isHittable {
      let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
      for host in [springboard, app] {
        let prompt = host.staticTexts.matching(
          NSPredicate(format: "label IN %@", ["Save Password?", "Lưu mật khẩu?"])
        ).firstMatch
        if prompt.waitForExistence(timeout: 3) {
          let decline = host.buttons.matching(
            NSPredicate(format: "label IN %@", ["Not Now", "Để sau", "Không phải bây giờ"])
          ).firstMatch
          XCTAssertTrue(decline.waitForExistence(timeout: 3))
          decline.tap()
          break
        }
      }
    }
    XCTAssertTrue(learn.wait(for: \.isHittable, toEqual: true, timeout: 10))
    learn.tap()
    return app
  }
}
