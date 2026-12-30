import Foundation

typealias Deck = Components.Schemas.Deck
typealias Flashcard = Components.Schemas.Card
typealias CardInput = Components.Schemas.CardInput

typealias NewCardType = CardInput.cardTypesPayloadPayload

struct VocabularyDraft: Identifiable {
  let id = UUID()
  let savedID: String?
  var fields: [String: String] = [:]
  var types: [NewCardType] = [.MEANING]
  private var sharesCloze = false
  var needsExample: Bool { sharesCloze || types.contains(.CLOZE) }
  var kind: CardInput.kindPayload = .WORD

  init(deck: Deck?) {
    savedID = deck?.id
    fields = ["name": deck?.name ?? "", "description": deck?.description ?? ""]
  }

  init(card: Flashcard?, siblings: [Flashcard] = []) {
    savedID = card?.id
    guard let card else { return }
    sharesCloze = siblings.contains { $0.itemId == card.itemId && $0.cardType == .CLOZE }
    types = [.init(rawValue: card.cardType.rawValue) ?? .MEANING]
    kind = .init(rawValue: card.kind.rawValue) ?? .WORD
    fields = [
      "front": card.front, "back": card.back, "lemma": card.lemma,
      "ipa": card.ipa ?? "", "meaningVi": card.meaningVi ?? "",
      "definitionEn": card.definitionEn ?? "", "example": card.example ?? "",
      "collocations": card.collocations?.joined(separator: "\n") ?? "",
      "commonMistake": card.commonMistake ?? "", "memoryHook": card.memoryHook ?? ""
    ]
  }

  func value(_ key: String) -> String? {
    guard let text = fields[key]?.trimmingCharacters(in: .whitespacesAndNewlines),
      !text.isEmpty else { return nil }
    return text
  }

  var input: CardInput? {
    guard let front = value("front"), let back = value("back") else { return nil }
    guard !types.isEmpty, !needsExample || value("example") != nil else { return nil }
    return CardInput(
      cardTypes: savedID == nil ? types : nil,
      front: front, back: back, lemma: value("lemma") ?? front, kind: kind,
      ipa: value("ipa"), meaningVi: value("meaningVi"), definitionEn: value("definitionEn"),
      example: value("example"),
      collocations: value("collocations")?.components(separatedBy: .newlines)
        .map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty },
      commonMistake: value("commonMistake"), memoryHook: value("memoryHook"))
  }
}
