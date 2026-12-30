import Foundation
import XCTest
@testable import EnglishUnlocked

final class FsrsVectorTests: XCTestCase {
  private struct Vectors: Decodable {
    let start: TimeInterval
    let cases: [SequenceCase]
  }

  private struct SequenceCase: Decodable {
    let name: String
    let retention: Double
    let reviews: [Review]
  }

  private struct Review: Decodable {
    let elapsedSeconds: TimeInterval
    let rating: FsrsCard.Rating
    let draw: Double
    let state: String
    let step: Int?
    let difficulty, stability, retrievability: Double
    let due: TimeInterval
  }

  func testReplaysReferenceSequences() throws {
    continueAfterFailure = false
    let url = try XCTUnwrap(Bundle(for: Self.self).url(forResource: "vectors", withExtension: "json"))
    let vectors = try JSONDecoder().decode(Vectors.self, from: Data(contentsOf: url))
    XCTAssertEqual(vectors.cases.count, 18)
    var count = 0
    for scenario in vectors.cases {
      var now = Date(timeIntervalSince1970: vectors.start)
      var card = FsrsCard(due: now)
      for (index, expected) in scenario.reviews.enumerated() {
        let label = "\(scenario.name) retention=\(scenario.retention) review=\(index + 1)"
        now.addTimeInterval(expected.elapsedSeconds)
        let result = card.review(expected.rating, at: now, retention: scenario.retention, draw: expected.draw)
        card = result.card
        XCTAssertEqual(card.state.rawValue, expected.state, label)
        XCTAssertEqual(card.step, expected.step, label)
        XCTAssertEqual(card.due.timeIntervalSince1970, expected.due, label)
        XCTAssertEqual(try XCTUnwrap(card.difficulty), expected.difficulty, accuracy: 1e-6, label)
        XCTAssertEqual(try XCTUnwrap(card.stability), expected.stability, accuracy: 1e-6, label)
        XCTAssertEqual(result.retrievabilityBefore, expected.retrievability, accuracy: 1e-6, label)
        count += 1
      }
    }
    XCTAssertEqual(count, 96)
  }
}
