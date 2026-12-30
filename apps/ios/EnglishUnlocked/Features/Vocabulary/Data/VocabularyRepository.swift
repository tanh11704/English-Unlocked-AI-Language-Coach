import Foundation
import OpenAPIURLSession

enum VocabularyError: Error { case invalid, duplicate }

actor VocabularyRepository {
  private let auth: AuthSession
  private let url: URL?
  #if DEBUG
    private var previewDecks: [Deck] = []
    private var previewCards: [String: [Flashcard]] = [:]
  #endif

  init(auth: AuthSession, url: URL?) {
    self.auth = auth
    self.url = url
  }

  private func request<T: Sendable>(_ action: @Sendable (Client) async throws -> T) async throws -> T {
    guard let url else { throw AuthError.server }
    return try await auth.perform { token in
      try await action(Client(serverURL: url, transport: URLSessionTransport(),
        middlewares: [SessionAuthorization(token: token)]))
    }
  }

  func decks() async throws -> [Deck] {
    #if DEBUG
      if url == nil { return previewDecks }
    #endif
    return try await request { client in
      switch try await client.listDecks() {
      case .ok(let response): return try response.body.json
      case .unauthorized: throw Unauthorized()
      default: throw AuthError.server
      }
    }
  }

  func cards(_ deck: String) async throws -> [Flashcard] {
    #if DEBUG
      if url == nil { return previewCards[deck] ?? [] }
    #endif
    return try await request { client in
      switch try await client.listCards(path: .init(deckId: deck)) {
      case .ok(let response): return try response.body.json
      case .unauthorized: throw Unauthorized()
      default: throw AuthError.server
      }
    }
  }

  func saveDeck(_ draft: VocabularyDraft) async throws {
    guard let name = draft.value("name") else { throw VocabularyError.invalid }
    let input = Components.Schemas.DeckInput(name: name, description: draft.value("description"))
    #if DEBUG
      if url == nil {
        let deck = Deck(id: draft.savedID ?? UUID().uuidString, name: name, description: input.description)
        previewDecks.removeAll { $0.id == deck.id }
        previewDecks.append(deck)
        return
      }
    #endif
    try await request { client in
      if let id = draft.savedID {
        switch try await client.updateDeck(path: .init(deckId: id), body: .json(input)) {
        case .ok: return
        case .unauthorized: throw Unauthorized()
        default: throw AuthError.server
        }
      } else {
        switch try await client.createDeck(body: .json(input)) {
        case .created: return
        case .unauthorized: throw Unauthorized()
        default: throw AuthError.server
        }
      }
    }
  }

  func saveCard(_ draft: VocabularyDraft, in deck: String) async throws {
    guard let input = draft.input else { throw VocabularyError.invalid }
    #if DEBUG
      if url == nil {
        let old = previewCards[deck]?.first { $0.id == draft.savedID }
        let itemID = old?.itemId ?? UUID().uuidString
        let siblings = previewCards[deck, default: []].filter { $0.itemId == itemID }
        var group = siblings
        if old == nil {
          group = draft.types.map { type in
            Flashcard(id: UUID().uuidString, itemId: itemID,
              cardType: .init(rawValue: type.rawValue) ?? .MEANING, front: input.front,
              back: input.back, lemma: input.lemma, kind: .init(rawValue: input.kind.rawValue) ?? .WORD)
          }
        }
        guard input.example != nil || !group.contains(where: { $0.cardType == .CLOZE }) else {
          throw VocabularyError.invalid
        }
        previewCards[deck]?.removeAll { $0.itemId == itemID }
        for card in group {
          let edited = card.id == draft.savedID
          previewCards[deck, default: []].append(Flashcard(id: card.id, itemId: itemID,
            cardType: card.cardType, front: edited ? input.front : card.front, back: edited ? input.back : card.back,
            lemma: input.lemma, kind: .init(rawValue: input.kind.rawValue) ?? .WORD, ipa: input.ipa,
            meaningVi: input.meaningVi, definitionEn: input.definitionEn, example: input.example,
            collocations: input.collocations, commonMistake: input.commonMistake, memoryHook: input.memoryHook))
        }
        return
      }
    #endif
    try await request { client in
      if let id = draft.savedID {
        switch try await client.updateCard(path: .init(deckId: deck, cardId: id), body: .json(input)) {
        case .ok: return
        case .unauthorized: throw Unauthorized()
        case .conflict: throw VocabularyError.duplicate
        default: throw AuthError.server
        }
      } else {
        switch try await client.createCard(path: .init(deckId: deck), body: .json(input)) {
        case .created: return
        case .unauthorized: throw Unauthorized()
        case .conflict: throw VocabularyError.duplicate
        default: throw AuthError.server
        }
      }
    }
  }

  func delete(deck: String, card: String?) async throws {
    #if DEBUG
      if url == nil {
        if let card { previewCards[deck]?.removeAll { $0.id == card } }
        else {
          previewDecks.removeAll { $0.id == deck }
          previewCards[deck] = nil
        }
        return
      }
    #endif
    try await request { client in
      if let card {
        switch try await client.deleteCard(path: .init(deckId: deck, cardId: card)) {
        case .noContent: return
        case .unauthorized: throw Unauthorized()
        default: throw AuthError.server
        }
      } else {
        switch try await client.deleteDeck(path: .init(deckId: deck)) {
        case .noContent: return
        case .unauthorized: throw Unauthorized()
        default: throw AuthError.server
        }
      }
    }
  }
}
