import SwiftUI

struct VocabularyScreen: View {
  let repository: VocabularyRepository
  var deck: Deck?
  /// Trang chủ bật cờ này rồi tạo lại màn, để form tạo bộ thẻ mở ngay khi màn xuất hiện.
  var creatingDeck: Binding<Bool> = .constant(false)
  @State private var decks: [Deck] = []
  @State private var cards: [Flashcard] = []
  @State private var draft: VocabularyDraft?
  @State private var deletion: String?
  @State private var busy = true
  @State private var failed = false
  @State private var deleteFailed = false

  var body: some View {
    List {
      Section {
        Label(deck == nil ? LocalizedStringKey("vocab.title") : LocalizedStringKey("vocab.hint"),
          systemImage: "rectangle.stack.fill")
          .font(DesignTokens.Typography.headline)
          .foregroundStyle(DesignTokens.Color.primary)
        if deck == nil { Text("vocab.intro").foregroundStyle(.secondary) }
        if deck == nil {
          NavigationLink { ReviewScreen(repository: repository) } label: {
            Label("review.title", systemImage: "rectangle.on.rectangle")
          }
        }
        Button {
          draft = deck == nil ? VocabularyDraft(deck: nil) : VocabularyDraft(card: nil)
        } label: {
          Label(LocalizedStringKey(deck == nil ? "vocab.newDeck" : "vocab.add"), systemImage: "plus")
            .frame(maxWidth: .infinity, minHeight: 36)
        }
        .buttonStyle(.borderedProminent)
        .foregroundStyle(DesignTokens.Color.primaryForeground)
        .disabled(busy || failed)
      }
      if busy {
        ProgressView("vocab.loading")
      } else if failed {
        Text("vocab.loadError")
        Button("vocab.retry") { Task { await load() } }
      } else if deck == nil {
        if decks.isEmpty { Text("vocab.empty").foregroundStyle(.secondary) }
        ForEach(decks, id: \.id) { item in
          NavigationLink {
            VocabularyScreen(repository: repository, deck: item)
              .navigationTitle(item.name)
          } label: {
            Label {
              VStack(alignment: .leading, spacing: DesignTokens.Spacing.xs) {
                Text(verbatim: item.name).font(DesignTokens.Typography.headline)
                if let note = item.description { Text(verbatim: note).foregroundStyle(.secondary) }
              }
            } icon: { Image(systemName: "books.vertical") }
          }
          .swipeActions { actions(VocabularyDraft(deck: item), id: item.id) }
          .contextMenu { actions(VocabularyDraft(deck: item), id: item.id) }
        }
      } else {
        if cards.isEmpty { Text("vocab.emptyCards").foregroundStyle(.secondary) }
        ForEach(cards, id: \.id) { card in
          Button { draft = VocabularyDraft(card: card, siblings: cards) } label: {
            VStack(alignment: .leading, spacing: DesignTokens.Spacing.xs) {
              Text(LocalizedKey("vocab." + card.cardType.rawValue)).font(.caption)
              Text(verbatim: card.front).font(.headline).foregroundStyle(DesignTokens.Color.foreground)
              Text(verbatim: card.back).foregroundStyle(DesignTokens.Color.mutedForeground)
              if card.cardType == .LISTENING { Text("vocab.noAudio").font(.caption) }
            }
          }
          .accessibilityElement(children: .combine)
          .swipeActions { actions(VocabularyDraft(card: card, siblings: cards), id: card.id) }
          .contextMenu { actions(VocabularyDraft(card: card, siblings: cards), id: card.id) }
        }
      }
      if deleteFailed { Text("vocab.failed").foregroundStyle(.red) }
    }
    .task {
      if creatingDeck.wrappedValue {
        creatingDeck.wrappedValue = false
        draft = VocabularyDraft(deck: nil)
      }
      await load()
    }
    .sheet(item: $draft) { value in
      VocabularyEditor(draft: value, isDeck: deck == nil) { edited in
        if let deck { try await repository.saveCard(edited, in: deck.id) }
        else { try await repository.saveDeck(edited) }
        draft = nil
        await load()
      }
    }
    .confirmationDialog(LocalizedStringKey(deck == nil ? "vocab.deleteDeck" : "vocab.deleteCard"),
      isPresented: Binding(get: { deletion != nil }, set: { if !$0 { deletion = nil } }),
      titleVisibility: .visible, presenting: deletion
    ) { id in
      Button("vocab.delete", role: .destructive) {
        Task {
          busy = true
          do {
            try await repository.delete(deck: deck?.id ?? id, card: deck == nil ? nil : id)
            await load()
          } catch { busy = false; deleteFailed = true }
        }
      }
      Button("vocab.cancel", role: .cancel) {}
    }
    .scrollContentBackground(.hidden)
    .background(DesignTokens.Color.background)
  }

  @ViewBuilder
  private func actions(_ value: VocabularyDraft, id: String) -> some View {
    Button("vocab.delete", role: .destructive) { deletion = id }
    Button("vocab.edit") { draft = value }
  }

  private func load() async {
    busy = true
    failed = false
    deleteFailed = false
    defer { busy = false }
    do {
      if let deck { cards = try await repository.cards(deck.id) }
      else { decks = try await repository.decks() }
    } catch { failed = true }
  }
}

private struct VocabularyEditor: View {
  @State var draft: VocabularyDraft
  let isDeck: Bool
  let save: (VocabularyDraft) async throws -> Void
  @Environment(\.dismiss) private var dismiss
  @State private var saving = false
  @State private var error: LocalizedKey?

  private var title: LocalizedStringKey {
    if isDeck { return draft.savedID == nil ? "vocab.newDeck" : "vocab.editDeck" }
    return draft.savedID == nil ? "vocab.add" : "vocab.editCard"
  }

  var body: some View {
    NavigationStack {
      Form {
        if isDeck {
          field("name")
          field("description")
        } else {
          if draft.savedID == nil {
            Section("vocab.types") {
              ForEach(NewCardType.allCases, id: \.self) { type in
                let label = Text(LocalizedKey("vocab." + type.rawValue))
                let selected = Binding(
                  get: { draft.types.contains(type) },
                  set: { enabled in
                    draft.types.removeAll { $0 == type }
                    if enabled { draft.types.append(type) }
                    error = nil
                  }
                )
                HStack {
                  label.frame(maxWidth: .infinity, alignment: .leading)
                    .contentShape(Rectangle())
                    .onTapGesture { selected.wrappedValue.toggle() }
                    .accessibilityHidden(true)
                  Toggle(isOn: selected) { label }
                    .labelsHidden()
                    .accessibilityLabel(label)
                }
              }
            }
          }
          Section {
            field("front")
            field("back")
            if draft.needsExample { field("example") }
          } footer: { Text("vocab.hint") }
          Section("vocab.more") {
            field("lemma")
            Picker("vocab.kind", selection: $draft.kind) {
              ForEach(CardInput.kindPayload.allCases, id: \.self) { kind in
                Text(LocalizedKey("vocab." + kind.rawValue)).tag(kind)
              }
            }
            ForEach(["ipa", "meaningVi", "definitionEn", "example", "collocations", "commonMistake", "memoryHook"], id: \.self) {
              if $0 != "example" || !draft.needsExample { field($0) }
            }
          }
        }
      }
      .safeAreaInset(edge: .top) {
        if let error { Text(error).foregroundStyle(.red).padding().background(.regularMaterial) }
      }
      .disabled(saving)
      .navigationTitle(title)
      .navigationBarTitleDisplayMode(.inline)
      .toolbar {
        ToolbarItem(placement: .cancellationAction) {
          Button("vocab.cancel") { dismiss() }.disabled(saving)
        }
        ToolbarItem(placement: .confirmationAction) {
          Button(LocalizedStringKey(isDeck ? "vocab.saveDeck" : "vocab.save")) {
            if !isDeck && draft.types.isEmpty {
              error = LocalizedKey("vocab.chooseType")
              return
            }
            if draft.needsExample && draft.value("example") == nil {
              error = LocalizedKey("vocab.needsExample")
              return
            }
            error = nil
            saving = true
            Task {
              defer { saving = false }
              do { try await save(draft) }
              catch VocabularyError.invalid { error = LocalizedKey("vocab.invalid") }
              catch VocabularyError.duplicate { error = LocalizedKey("vocab.duplicate") }
              catch { self.error = LocalizedKey("vocab.failed") }
            }
          }.disabled(saving)
        }
      }
    }.interactiveDismissDisabled(saving)
  }

  private func field(_ key: String) -> some View {
    let label = LocalizedStringKey("vocab." + key)
    let binding = Binding(get: { draft.fields[key] ?? "" }, set: { draft.fields[key] = $0 })
    return VStack(alignment: .leading, spacing: DesignTokens.Spacing.xs) {
      Text(label).font(.caption).foregroundStyle(.secondary)
      TextField(label, text: binding, axis: key == "name" ? .horizontal : .vertical)
        .textInputAutocapitalization(.never)
        .autocorrectionDisabled()
        .accessibilityLabel(Text(label))
    }
  }
}
