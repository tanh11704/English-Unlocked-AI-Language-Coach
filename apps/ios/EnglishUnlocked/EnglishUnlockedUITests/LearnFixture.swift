import XCTest

extension XCTestCase {
  /// The simulator may keep the previous Debug session in Keychain across launches.
  @MainActor
  func launchLearn(cards: [(word: String, meaning: String)] = []) -> XCUIApplication {
    let app = XCUIApplication()
    let credential = UUID().uuidString
    app.launchEnvironment["EUALC_UI_TEST_PASSWORD"] = credential
    if !cards.isEmpty {
      app.launchEnvironment["EUALC_UI_TEST_CARDS"] = cards.map { "\($0.word)=\($0.meaning)" }.joined(separator: ";")
    }
    app.launchArguments = ["-AppleLanguages", "(vi)", "-AppleLocale", "vi_VN"]
    app.launch()

    // TabView can expose the tab button outside a tab bar on newer iOS layouts.
    let learn = app.buttons["Học"]
    let email = app.textFields["Email"]
    let didLogin = !learn.exists && email.waitForExistence(timeout: 8)
    if didLogin {
      email.tap()
      email.typeText("an@example.com")
      let password = app.secureTextFields["Mật khẩu"]
      XCTAssertTrue(password.waitForExistence(timeout: 5))
      password.tap()
      password.typeText(credential + "\n")
    }
    XCTAssertTrue(learn.waitForExistence(timeout: 10), "Cần đăng nhập trước khi mở tab Học")

    // A fresh simulator can show the Save Password prompt shortly after login completes.
    let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
    func dismissSavePassword(springboardTimeout: TimeInterval, appTimeout: TimeInterval) -> Bool {
      for (host, timeout) in [(springboard, springboardTimeout), (app, appTimeout)] {
        let prompt = host.staticTexts.matching(
          NSPredicate(format: "label IN %@", ["Save Password?", "Lưu mật khẩu?"])
        ).firstMatch
        if prompt.waitForExistence(timeout: timeout) {
          let decline = host.buttons.matching(
            NSPredicate(format: "label IN %@", ["Not Now", "Để sau", "Không phải bây giờ"])
          ).firstMatch
          if decline.waitForExistence(timeout: 3) {
            decline.tap()
            return true
          }
        }
      }
      return false
    }

    if didLogin {
      _ = dismissSavePassword(springboardTimeout: 3, appTimeout: 1)
    }
    if !learn.wait(for: \.isHittable, toEqual: true, timeout: 5) {
      _ = dismissSavePassword(springboardTimeout: 3, appTimeout: 2)
      XCTAssertTrue(learn.wait(for: \.isHittable, toEqual: true, timeout: 10))
    }
    learn.tap()
    return app
  }
}
