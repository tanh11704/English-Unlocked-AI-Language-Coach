import Foundation
import OpenAPIURLSession

enum VocabularyError: Error { case invalid, duplicate }

actor VocabularyRepository {
  private let auth: AuthSession
  private let url: URL?
  #if DEBUG
    private var previewDecks: [Deck] = []
    private var previewCards: [String: [Flashcard]] = [:]
    private var previewSchedule: [String: FsrsCard] = [:]
    private var previewRetention = 0.90
  #endif

  init(auth: AuthSession, url: URL?) {
    self.auth = auth
    self.url = url
    #if DEBUG
      // Thẻ mẫu cho UI test, dạng "apple=quả táo;book=quyển sách", để test ôn tập không phải gõ tay từng thẻ.
      if url == nil, let seed = ProcessInfo.processInfo.environment["EUALC_UI_TEST_CARDS"] {
        let deck = Deck(id: UUID().uuidString, name: "Words", description: nil)
        previewDecks = [deck]
        previewCards[deck.id] = seed.split(separator: ";").map { entry in
          let pair = entry.split(separator: "=", maxSplits: 1).map(String.init)
          return Flashcard(id: UUID().uuidString, itemId: UUID().uuidString, cardType: .MEANING,
            front: pair[0], back: "noun", lemma: pair[0], kind: .WORD, meaningVi: pair.last)
        }
      }
    #endif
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

extension VocabularyRepository {
  func dueReviews() async throws -> [Components.Schemas.DueReview] {
    #if DEBUG
      if url == nil {
        let now = Date()
        return previewDecks.flatMap { previewCards[$0.id] ?? [] }.compactMap { card in
          let state = previewSchedule[card.id] ?? FsrsCard(due: now)
          guard card.cardType != .LISTENING, state.due <= now else { return nil }
          func interval(_ rating: FsrsCard.Rating) -> Int64 {
            let result = state.review(rating, at: now, retention: previewRetention, draw: 0.5)
            return Int64(result.card.due.timeIntervalSince(now).rounded())
          }
          return .init(card: card, intervals: .init(
            again: interval(.again), hard: interval(.hard), good: interval(.good), easy: interval(.easy)))
        }
      }
    #endif
    return try await request { client in
      switch try await client.listDueReviews() {
      case .ok(let response): return try response.body.json
      case .unauthorized: throw Unauthorized()
      default: throw AuthError.server
      }
    }
  }

  func submitReview(_ input: Components.Schemas.ReviewInput) async throws {
    #if DEBUG
      if url == nil {
        let now = Date()
        let state = previewSchedule[input.cardId] ?? FsrsCard(due: now)
        let rating: FsrsCard.Rating = switch input.rating {
        case .AGAIN: .again
        case .HARD: .hard
        case .GOOD: .good
        case .EASY: .easy
        }
        previewSchedule[input.cardId] = state.review(
          rating, at: now, retention: previewRetention, draw: 0.5
        ).card
        return
      }
    #endif
    try await request { client in
      switch try await client.submitReview(body: .json(input)) {
      case .ok: return
      case .unauthorized: throw Unauthorized()
      case .notFound, .conflict: throw VocabularyError.invalid
      default: throw AuthError.server
      }
    }
  }

  func reviewSettings() async throws -> Double {
    #if DEBUG
      if url == nil { return previewRetention }
    #endif
    return try await request { client in
      switch try await client.getReviewSettings() {
      case .ok(let response): return try response.body.json.desiredRetention
      case .unauthorized: throw Unauthorized()
      default: throw AuthError.server
      }
    }
  }

  @discardableResult
  func saveReviewSettings(_ retention: Double) async throws -> Double {
    guard retention.isFinite else { throw VocabularyError.invalid }
    let scaled = retention * 100
    let percent = Int(scaled.rounded())
    guard (80...97).contains(percent), abs(scaled - Double(percent)) < 1e-9 else {
      throw VocabularyError.invalid
    }
    let normalized = Double(percent) / 100.0
    #if DEBUG
      if url == nil {
        previewRetention = normalized
        return normalized
      }
    #endif
    return try await request { client in
      switch try await client.putReviewSettings(body: .json(.init(desiredRetention: normalized))) {
      case .ok(let response): return try response.body.json.desiredRetention
      case .badRequest: throw VocabularyError.invalid
      case .unauthorized: throw Unauthorized()
      default: throw AuthError.server
      }
    }
  }
}
