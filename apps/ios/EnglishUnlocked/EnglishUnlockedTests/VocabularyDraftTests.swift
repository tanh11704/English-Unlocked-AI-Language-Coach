import XCTest
@testable import EnglishUnlocked

final class VocabularyDraftTests: XCTestCase {
  func testQuickCardRequiresBothSidesAndDefaultsToWord() throws {
    var draft = VocabularyDraft(card: nil)
    draft.fields = ["front": " water ", "back": "  "]
    XCTAssertNil(draft.input)
    draft.fields["back"] = "nước"
    let input = try XCTUnwrap(draft.input)
    XCTAssertEqual(input.front, "water")
    XCTAssertEqual(input.lemma, "water")
    XCTAssertEqual(input.kind, .WORD)
    XCTAssertEqual(input.back, "nước")
  }

  /// Nghĩa tiếng Việt quyết định thẻ có được ôn bằng cách gõ đáp án hay không.
  func testVietnameseMeaningIsSavedAndReopened() throws {
    var draft = VocabularyDraft(card: nil)
    draft.fields = ["front": "apple", "back": "noun", "meaningVi": " quả táo "]
    XCTAssertEqual(try XCTUnwrap(draft.input).meaningVi, "quả táo")
    let card = Flashcard(id: "card", itemId: "item", cardType: .MEANING,
      front: "apple", back: "noun", lemma: "apple", kind: .WORD, meaningVi: "quả táo")
    XCTAssertEqual(try XCTUnwrap(VocabularyDraft(card: card).input).meaningVi, "quả táo")
  }

  func testEditingPreservesVocabularyDetails() throws {
    let card = Flashcard(id: "card", itemId: "item", cardType: .MEANING,
      front: "drinking water", back: "nước uống", lemma: "water", kind: .PHRASE,
      example: "I need drinking water.", collocations: ["cold water", "hot water"])
    var draft = VocabularyDraft(card: card)
    draft.fields["back"] = "nước để uống"
    let input = try XCTUnwrap(draft.input)
    XCTAssertEqual(draft.savedID, card.id)
    XCTAssertEqual(input.lemma, card.lemma)
    XCTAssertEqual(input.kind, .PHRASE)
    XCTAssertEqual(input.example, card.example)
    XCTAssertEqual(input.collocations, card.collocations)
    XCTAssertEqual(input.back, "nước để uống")
  }

  func testCardTypesPreserveOrderAndRequireContext() throws {
    var draft = VocabularyDraft(card: nil)
    draft.fields = ["front": "water", "back": "nước"]
    XCTAssertEqual(draft.input?.cardTypes, [.MEANING])
    draft.types = []
    XCTAssertNil(draft.input)
    draft.types = [.SPEAKING, .LISTENING]
    XCTAssertEqual(draft.input?.cardTypes, [.SPEAKING, .LISTENING])
    draft.types += [.MEANING, .CLOZE]
    draft.fields["example"] = "   "
    XCTAssertNil(draft.input)
    draft.fields["example"] = "Water, please."
    XCTAssertEqual(draft.input?.cardTypes, [.SPEAKING, .LISTENING, .MEANING, .CLOZE])
  }

  func testEditPreservesSharedClozeContextAndOmitsTypes() throws {
    let meaning = Flashcard(id: "one", itemId: "item", cardType: .MEANING,
      front: "water", back: "nước", lemma: "water", kind: .WORD, example: "Water, please.")
    var cloze = meaning
    cloze.id = "two"
    cloze.cardType = .CLOZE
    var draft = VocabularyDraft(card: meaning, siblings: [cloze])
    let input = try XCTUnwrap(draft.input)
    XCTAssertNil(input.cardTypes)
    draft.fields["example"] = ""
    XCTAssertNil(draft.input)
  }
}
