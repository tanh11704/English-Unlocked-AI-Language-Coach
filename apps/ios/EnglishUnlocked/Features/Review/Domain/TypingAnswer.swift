import Foundation

struct TypingAnswer {
  enum Result { case exact, near, incorrect }

  let typed: String
  let expected: String
  let removed: String
  let added: String
  let offset: Int
  let result: Result

  init(_ input: String, expected target: String) {
    typed = input.trimmingCharacters(in: .whitespacesAndNewlines)
    expected = target.trimmingCharacters(in: .whitespacesAndNewlines)
    let a = Array(typed)
    let b = Array(expected)
    // Removing the common prefix and suffix leaves at most one character
    // on each side exactly when the Levenshtein distance is at most one.
    var start = 0
    let limit = min(a.count, b.count)
    while start < limit && a[start].lowercased() == b[start].lowercased() {
      start += 1
    }
    var endA = a.count
    var endB = b.count
    while endA > start && endB > start && a[endA - 1].lowercased() == b[endB - 1].lowercased() {
      endA -= 1
      endB -= 1
    }
    offset = start
    removed = String(a[start..<endA])
    added = String(b[start..<endB])
    let width = max(endA, endB) - start
    if width == 0 {
      result = .exact
    } else {
      result = width == 1 && b.count >= 5 ? .near : .incorrect
    }
  }
}
