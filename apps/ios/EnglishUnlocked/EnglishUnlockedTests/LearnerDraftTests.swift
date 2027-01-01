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

  func testPreviewForEveryStyleAndLevel() throws {
    let path = try XCTUnwrap(Bundle.main.path(forResource: "vi", ofType: "lproj"))
    let vietnamese = try XCTUnwrap(Bundle(path: path))
    let jokes = [
      "“Go” hơi trễ hẹn với hôm qua rồi.",
      "“Go” vẫn đang tải bản cập nhật của hôm qua!",
      "“Go” đặt vé về hôm qua mà leo nhầm tàu tới ngày mai!",
    ]
    var draft = LearnerDraft()
    var seriousReplies = Set<String>()
    for style in LearningProfile.personalityIdPayload.allCases {
      let alwaysSerious = style == .HR_RECRUITER || style == .IELTS_EXAMINER
      draft.personality = style
      var replies = Set<String>()
      for level in 0...3 {
        draft.roastLevel = level
        let lines = draft.previewKeys.map { vietnamese.localizedString(forKey: $0, value: "", table: nil) }
        let name = "\(style.rawValue) \(level)"
        XCTAssertFalse(lines.contains(""), "Thiếu chuỗi: \(name)")
        XCTAssertTrue(lines[0].contains("went"), name)
        XCTAssertEqual(Array(lines.dropFirst()), alwaysSerious || level == 0 ? [] : [jokes[level - 1]], name)
        replies.insert(lines.joined(separator: "\n"))
        if level == 0 { seriousReplies.insert(lines[0]) }
      }
      XCTAssertEqual(replies.count, alwaysSerious ? 1 : 4, style.rawValue)
    }
    XCTAssertEqual(seriousReplies.count, 8)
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
