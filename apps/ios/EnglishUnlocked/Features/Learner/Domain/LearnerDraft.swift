import Foundation

typealias LearningProfile = Components.Schemas.LearnerProfile

struct LearnerDraft: Equatable {
  var profile: LearningProfile
  var minutes: String
  var profession: String
  var stack: String

  init(_ saved: LearningProfile? = nil) {
    let value = saved ?? LearningProfile(
      goals: [], dailyMinutes: 30, sourceLanguage: "vi", targetLanguage: "en", locale: "en-US")
    profile = value
    minutes = String(value.dailyMinutes)
    profession = value.profession ?? ""
    stack = value.techStack?.joined(separator: ", ") ?? ""
  }

  var personality: LearningProfile.personalityIdPayload {
    get { profile.personalityId ?? .FRIENDLY_MENTOR }
    set { profile.personalityId = newValue }
  }

  var roastLevel: Int {
    get { profile.roastLevel ?? 1 }
    set { profile.roastLevel = newValue }
  }

  var validated: LearningProfile? {
    guard !profile.goals.isEmpty, let total = Int(minutes), (5...240).contains(total) else {
      return nil
    }
    var result = profile
    result.dailyMinutes = total
    let job = profession.trimmingCharacters(in: .whitespacesAndNewlines)
    result.profession = job.isEmpty ? nil : job
    result.techStack = stack.split(separator: ",")
      .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty }
    return result
  }
}
