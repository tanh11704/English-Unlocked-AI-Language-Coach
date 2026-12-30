import XCTest

@testable import EnglishUnlocked

final class ReviewSettingsTests: XCTestCase {
  private func makeRepository() -> VocabularyRepository {
    let session = AuthSession(
      repository: StubAuthRepository(),
      store: InMemoryTokenStore(),
      onSessionExpired: {}
    )
    return VocabularyRepository(auth: session, url: nil)
  }

  func testDefaultsSavesAndValidatesRetention() async throws {
    let repository = makeRepository()
    let initial = try await repository.reviewSettings()
    XCTAssertEqual(initial, 0.90, accuracy: 1e-9)

    let relaxed = try await repository.saveReviewSettings(0.80)
    XCTAssertEqual(relaxed, 0.80, accuracy: 1e-9)
    let storedRelaxed = try await repository.reviewSettings()
    XCTAssertEqual(storedRelaxed, 0.80, accuracy: 1e-9)

    let strict = try await repository.saveReviewSettings(0.97)
    XCTAssertEqual(strict, 0.97, accuracy: 1e-9)
    let storedStrict = try await repository.reviewSettings()
    XCTAssertEqual(storedStrict, 0.97, accuracy: 1e-9)

    for invalid in [0.79, 0.98, 0.905, Double.nan, Double.infinity, -Double.infinity] {
      do {
        _ = try await repository.saveReviewSettings(invalid)
        XCTFail("Expected invalid error for \(invalid)")
      } catch VocabularyError.invalid {
        let current = try await repository.reviewSettings()
        XCTAssertEqual(current, 0.97, accuracy: 1e-9)
      }
    }
  }

  func testRetentionUpdatesPreviewEasyInterval() async throws {
    let repository = makeRepository()
    var deckDraft = VocabularyDraft(deck: nil)
    deckDraft.fields = ["name": "Drinks"]
    try await repository.saveDeck(deckDraft)
    let decks = try await repository.decks()
    let deck = try XCTUnwrap(decks.first)

    var cardDraft = VocabularyDraft(card: nil)
    cardDraft.fields = ["front": "water", "back": "nước"]
    try await repository.saveCard(cardDraft, in: deck.id)

    func easyInterval() async throws -> Int64 {
      let due = try await repository.dueReviews()
      let item = try XCTUnwrap(due.first)
      return item.intervals.easy
    }

    let defaultInterval = try await easyInterval()
    try await repository.saveReviewSettings(0.80)
    let relaxed = try await easyInterval()
    try await repository.saveReviewSettings(0.97)
    let strict = try await easyInterval()

    XCTAssertTrue(strict < defaultInterval && defaultInterval < relaxed)
  }
}
