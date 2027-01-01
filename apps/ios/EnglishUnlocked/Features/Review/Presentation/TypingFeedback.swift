import SwiftUI

struct TypingFeedback: View {
  let answer: TypingAnswer

  var body: some View {
    VStack(spacing: DesignTokens.Spacing.xs) {
      switch answer.result {
      case .exact: Text("review.exact").bold()
      case .near:
        Text("review.near").bold()
        Text("review.suggestHard")
      case .incorrect: Text("review.incorrect").bold()
      }
      Text("review.typed").font(.caption)
      marked(answer.typed, length: answer.removed.count, deletion: true)
      Text("review.expected").font(.caption)
      marked(answer.expected, length: answer.added.count, deletion: false)
      if answer.result != .exact {
        Text(verbatim: correction).font(.callout)
      }
    }
  }

  private func marked(_ value: String, length: Int, deletion: Bool) -> Text {
    var text = AttributedString(value)
    let start = text.characters.index(text.startIndex, offsetBy: answer.offset)
    let end = text.characters.index(start, offsetBy: length)
    if deletion {
      text[start..<end].strikethroughStyle = .single
    } else {
      text[start..<end].underlineStyle = .single
    }
    return Text(text).font(.title2)
  }

  private var correction: String {
    func label(_ value: String) -> String {
      value == " " ? LocalizedKey("review.space").text : value
    }
    let key: String
    switch (answer.removed.count, answer.added.count) {
    case (0, 1): key = "review.missing"
    case (1, 0): key = "review.extra"
    case (1, 1): key = "review.replace"
    default: key = "review.compare"
    }
    return LocalizedKey(key).text
      .replacingOccurrences(of: "{removed}", with: label(answer.removed))
      .replacingOccurrences(of: "{added}", with: label(answer.added))
  }
}

struct SkippedFeedback: View {
  let lemma: String

  var body: some View {
    VStack(spacing: DesignTokens.Spacing.xs) {
      Text("review.skipped").bold()
      Text("review.expected").font(.caption)
      Text(verbatim: lemma).font(.title2.bold())
    }
  }
}
