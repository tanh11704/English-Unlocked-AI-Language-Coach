import Foundation

typealias InterestTopics = Components.Schemas.LearnerInterests

struct InterestDraft: Equatable {
  static let choices = ["tech", "travel", "football", "food", "music"]
  var tags: Set<String>
  var text: String

  init(_ saved: InterestTopics? = nil) {
    tags = Set(saved?.tags ?? [])
    text = saved?.customText ?? ""
  }

  var validated: InterestTopics? {
    let topic = text.trimmingCharacters(in: .whitespacesAndNewlines)
    guard tags.count >= 3 || !topic.isEmpty else { return nil }
    return InterestTopics(tags: tags.sorted(), customText: topic.isEmpty ? nil : topic)
  }
}
