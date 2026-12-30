import SwiftUI

struct ReviewScreen: View {
  typealias Input = Components.Schemas.ReviewInput
  typealias Rating = Input.ratingPayload

  let repository: VocabularyRepository
  @State private var cards: [Components.Schemas.DueReview] = []
  @State private var revealed = false
  @State private var draft = ""
  @State private var answer: TypingAnswer?
  @State private var busy = true
  @State private var failure: LocalizedStringKey?
  @State private var pending: Input?
  @State private var showSettings = false
  @Environment(\.locale) private var locale

  var body: some View {
    ScrollView {
      VStack(spacing: 20) {
        if let current = cards.first {
          let meaning = current.card.meaningVi?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
          let typing = current.card.cardType == .MEANING && !meaning.isEmpty
          Text(LocalizedStringKey(revealed ? "vocab." + current.card.cardType.rawValue : "review.hint"))
            .foregroundStyle(.secondary)
          VStack(spacing: 24) {
            Text(verbatim: typing ? meaning : current.card.front)
              .font(.largeTitle.bold())
            if let answer {
              TypingFeedback(answer: answer)
            } else if typing {
              TextField("review.typing", text: $draft)
                .textFieldStyle(.roundedBorder)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .submitLabel(.done)
                .onSubmit { check(current.card.lemma) }
            } else if revealed {
              Divider()
              Text(verbatim: current.card.back).font(.title2)
            }
          }
          .multilineTextAlignment(.center)
          .padding(24)
          .frame(maxWidth: .infinity, minHeight: 220)
          .background(.background, in: RoundedRectangle(cornerRadius: 22))
          if revealed {
            let times = current.intervals
            let seconds = [times.again, times.hard, times.good, times.easy]
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 140))], spacing: 12) {
              ForEach(Array(Rating.allCases.enumerated()), id: \.element) { index, rating in
                Button {
                  let input = Input(clientReviewId: UUID().uuidString, cardId: current.card.id, rating: rating)
                  pending = input
                  Task { await submit(input) }
                } label: {
                  VStack(spacing: 5) {
                    Text(LocalizedStringKey("review." + rating.rawValue)).bold()
                    Text(LocalizedStringKey("review." + rating.rawValue + "Hint")).font(.subheadline)
                    Text(verbatim: interval(seconds[index])).font(.callout.monospacedDigit())
                  }
                  .multilineTextAlignment(.center)
                  .frame(maxWidth: .infinity, minHeight: 88)
                  .padding(.vertical, 6)
                }
                .buttonStyle(.bordered)
                .accessibilityElement(children: .combine)
              }
            }
            .disabled(busy || pending != nil)
          } else if typing {
            Button("review.check") { check(current.card.lemma) }
              .buttonStyle(.borderedProminent).controlSize(.large)
              .disabled(draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
          } else {
            Button("review.show") { revealed = true }
              .buttonStyle(.borderedProminent).controlSize(.large)
          }
        } else if !busy && failure == nil {
          Image(systemName: "checkmark.circle").font(.largeTitle).accessibilityHidden(true)
          Text("review.done").font(.headline)
        }
        if busy { ProgressView("vocab.loading") }
        if let failure {
          Text(failure)
          Button("vocab.retry") {
            Task {
              if let pending { await submit(pending) } else { await load() }
            }
          }.buttonStyle(.borderedProminent)
        }
      }
      .padding()
    }
    .background(DesignTokens.Color.background)
    .navigationTitle("review.title")
    .toolbar {
      ToolbarItem(placement: .topBarTrailing) {
        Button { showSettings = true } label: {
          Label("review.settings", systemImage: "slider.horizontal.3")
        }
        .disabled(pending != nil)
      }
    }
    .sheet(isPresented: $showSettings) {
      ReviewSettingsSheet(repository: repository) {
        showSettings = false
        resetAnswer()
        pending = nil
        Task { await load() }
      }
    }
    .task { await load() }
  }

  private func check(_ lemma: String) {
    guard !draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return }
    answer = TypingAnswer(draft, expected: lemma)
    revealed = true
  }

  private func resetAnswer() {
    revealed = false
    draft = ""
    answer = nil
  }

  private func interval(_ seconds: Int64) -> String {
    func unit(_ n: Int64, _ key: String) -> String {
      let label = String(localized: String.LocalizationValue("review." + key + (n == 1 ? "" : "s")), locale: locale)
      return "\(n) \(label)"
    }
    if seconds >= 86400 { return unit(seconds / 86400, "day") }
    if seconds < 60 { return unit(seconds, "second") }
    let minutes = unit(seconds / 60, "minute")
    return seconds % 60 == 0 ? minutes : minutes + " " + unit(seconds % 60, "second")
  }

  private func load() async {
    busy = true
    failure = nil
    defer { busy = false }
    do { cards = try await repository.dueReviews() }
    catch { failure = "vocab.loadError" }
  }

  private func submit(_ input: Input) async {
    busy = true
    failure = nil
    defer { busy = false }
    do {
      try await repository.submitReview(input)
      pending = nil
      resetAnswer()
      cards.removeFirst()
      if cards.isEmpty { await load() }
    } catch VocabularyError.invalid {
      pending = nil
      resetAnswer()
      cards = []
      failure = "review.changed"
    } catch {
      failure = "review.failed"
    }
  }
}

private struct ReviewSettingsSheet: View {
  let repository: VocabularyRepository
  let saved: () -> Void
  @Environment(\.dismiss) private var dismiss
  @State private var percent = 90
  @State private var showChoices = false
  @State private var loaded = false
  @State private var loadFailed = false
  @State private var saving = false
  @State private var saveFailed = false

  var body: some View {
    NavigationStack {
      Form {
        if loaded {
          Section {
            Button {
              showChoices.toggle()
            } label: {
              HStack {
                Text("review.retention")
                  .foregroundStyle(DesignTokens.Color.foreground)
                Spacer()
                Text(verbatim: "\(percent)%")
                  .foregroundStyle(.secondary)
                Image(systemName: showChoices ? "chevron.up" : "chevron.down")
                  .font(.footnote)
                  .foregroundStyle(.secondary)
                  .accessibilityHidden(true)
              }
            }
            if showChoices {
              LazyVGrid(columns: [GridItem(.adaptive(minimum: 72))], spacing: DesignTokens.Spacing.xs) {
                ForEach(80...97, id: \.self) { value in
                  retentionButton(value)
                }
              }
              .padding(.vertical, DesignTokens.Spacing.xs)
            }
          } footer: {
            Text("review.retentionHint")
          }
          if saveFailed {
            Section {
              Text("review.settingsSaveError").foregroundStyle(.red)
            }
          }
        } else if loadFailed {
          Text("review.settingsLoadError")
          Button("vocab.retry") { Task { await load() } }
        } else {
          ProgressView("vocab.loading")
        }
      }
      .disabled(saving)
      .navigationTitle("review.settings")
      .navigationBarTitleDisplayMode(.inline)
      .toolbar {
        ToolbarItem(placement: .cancellationAction) {
          Button("vocab.cancel") { dismiss() }.disabled(saving)
        }
        ToolbarItem(placement: .confirmationAction) {
          Button("review.saveSettings") {
            Task { await save() }
          }
          .disabled(!loaded || saving)
        }
      }
      .task { if !loaded { await load() } }
    }
    .interactiveDismissDisabled(saving)
  }

  @ViewBuilder
  private func retentionButton(_ value: Int) -> some View {
    let selected = percent == value
    let button = Button {
      percent = value
      showChoices = false
    } label: {
      Text(verbatim: "\(value)%")
        .font(selected ? .callout.bold() : .callout)
        .frame(maxWidth: .infinity, minHeight: 36)
    }
    .accessibilityAddTraits(selected ? .isSelected : [])
    if selected {
      button.buttonStyle(.borderedProminent).tint(DesignTokens.Color.primary)
    } else {
      button.buttonStyle(.bordered).tint(.secondary)
    }
  }

  private func load() async {
    loadFailed = false
    do {
      let value = try await repository.reviewSettings()
      percent = min(97, max(80, Int((value * 100).rounded())))
      loaded = true
    } catch {
      loadFailed = true
    }
  }

  private func save() async {
    saving = true
    saveFailed = false
    defer { saving = false }
    do {
      try await repository.saveReviewSettings(Double(percent) / 100.0)
      saved()
    } catch {
      saveFailed = true
      AccessibilityNotification.Announcement(LocalizedKey("review.settingsSaveError").text).post()
    }
  }
}
