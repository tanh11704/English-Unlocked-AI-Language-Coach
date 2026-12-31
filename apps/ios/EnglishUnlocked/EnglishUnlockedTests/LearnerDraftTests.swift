import XCTest
@testable import EnglishUnlocked

final class LearnerDraftTests: XCTestCase {
  func testCoachingPreferencesRoundTrip() throws {
    var draft = LearnerDraft()
    draft.profile.goals = ["CONVERSATION"]
    XCTAssertEqual(draft.personality, .FRIENDLY_MENTOR)
    XCTAssertEqual(draft.roastLevel, 1)
    XCTAssertEqual(LearningProfile.personalityIdPayload.allCases.count, 8)
    for style in LearningProfile.personalityIdPayload.allCases {
      for level in 0...3 {
        draft.personality = style
        draft.roastLevel = level
        let saved = LearnerDraft(try XCTUnwrap(draft.validated))
        XCTAssertEqual(saved.personality, style)
        XCTAssertEqual(saved.roastLevel, level)
      }
    }
  }

  func testGoalsAndTimeBounds() {
    var draft = LearnerDraft()
    XCTAssertNil(draft.validated)
    draft.profile.goals = ["CONVERSATION", "INTERVIEW"]
    for value in [5, 20, 25, 30, 60, 90, 240] {
      draft.minutes = String(value)
      XCTAssertEqual(draft.validated?.dailyMinutes, value)
    }
    for value in ["", "4", "241", "5.5"] {
      draft.minutes = value
      XCTAssertNil(draft.validated)
    }
  }

  func testReopeningPreservesSettings() throws {
    var draft = LearnerDraft()
    draft.profile.goals = ["CONVERSATION"]
    draft.profession = " Developer "
    draft.stack = "Swift, Kotlin, "
    draft.profile.locale = "en-GB"
    let saved = try XCTUnwrap(draft.validated)
    XCTAssertEqual(saved.techStack, ["Swift", "Kotlin"])
    XCTAssertEqual(saved.profession, "Developer")
    XCTAssertEqual(saved.sourceLanguage, "vi")
    XCTAssertEqual(saved.targetLanguage, "en")
    XCTAssertEqual(saved.locale, "en-GB")
    XCTAssertEqual(LearnerDraft(saved).validated, saved)
  }
}
