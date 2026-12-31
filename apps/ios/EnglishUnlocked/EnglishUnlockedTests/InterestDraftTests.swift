import XCTest

@testable import EnglishUnlocked

final class InterestDraftTests: XCTestCase {
  func testTagsOrOwnTopic() {
    var draft = InterestDraft()
    draft.text = " Nuôi mèo "
    XCTAssertEqual(draft.validated?.customText, "Nuôi mèo")
    draft.text = "  "
    draft.tags = ["food", "tech"]
    XCTAssertNil(draft.validated)
    draft.tags.insert("music")
    XCTAssertEqual(draft.validated?.tags, ["food", "music", "tech"])
    XCTAssertNil(draft.validated?.customText)
  }
}
