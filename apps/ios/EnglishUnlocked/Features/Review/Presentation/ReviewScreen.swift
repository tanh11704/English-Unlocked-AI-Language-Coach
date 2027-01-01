import SwiftUI

struct ReviewScreen: View {
  typealias Input = Components.Schemas.ReviewInput
  typealias Rating = Input.ratingPayload

  let repository: VocabularyRepository
  @State private var cards: [Components.Schemas.DueReview] = []
  @State private var total = 0
  @State private var reviewed = false
  @State private var revealed = false
  @State private var draft = ""
  @State private var answer: TypingAnswer?
  @State private var busy = true
  @State private var failure: LocalizedStringKey?
  @State private var pending: Input?
  @State private var showSettings = false
  @FocusState private var typingFocused: Bool
  @Environment(\.locale) private var locale

  var body: some View {
    ScrollView {
      VStack(spacing: 20) {
        if let current = cards.first {
          let meaning = meaning(of: current)
          let typing = !meaning.isEmpty
          Text(verbatim: progress).font(.callout.monospacedDigit())
          Text(LocalizedStringKey(revealed ? "vocab." + current.card.cardType.rawValue : "review.hint"))
            .foregroundStyle(.secondary)
          VStack(spacing: 24) {
            Text(verbatim: typing ? meaning : current.card.front)
              .font(.largeTitle.bold())
            if let answer {
              TypingFeedback(answer: answer)
            } else if typing && revealed {
              SkippedFeedback(lemma: current.card.lemma)
            } else if typing {
              TextField("review.typing", text: $draft)
                .textFieldStyle(.roundedBorder)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .submitLabel(.done)
                .onSubmit { check(current.card.lemma) }
                .focused($typingFocused)
                .onAppear { typingFocused = true }
            } else if revealed {
              Divider()
              Text(verbatim: current.card.back).font(.title2)
            }
          }
          .multilineTextAlignment(.center)
          .padding(24)
          .frame(maxWidth: .infinity, minHeight: typing && !revealed ? nil : 220)
          .background(.background, in: RoundedRectangle(cornerRadius: 22))
          if revealed {
            let times = current.intervals
            // Bỏ qua phần gõ nghĩa là chưa nhớ, nên chỉ chấm được Again.
            let ratings = typing && answer == nil ? [Rating.AGAIN] : Rating.allCases
            let seconds = [times.again, times.hard, times.good, times.easy]
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 140))], spacing: 12) {
              ForEach(Array(ratings.enumerated()), id: \.element) { index, rating in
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
          } else if !typing {
            Button("review.show") { revealed = true }
              .buttonStyle(.borderedProminent).controlSize(.large)
          }
        } else if !busy && failure == nil {
          Image(systemName: "checkmark.circle").font(.largeTitle).accessibilityHidden(true)
          Text(reviewed ? "review.done" : "review.nothingDue").font(.headline)
          if reviewed { Text("review.doneNext").multilineTextAlignment(.center) }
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
    // Ghim ngoài vùng cuộn để bàn phím không che, kể cả trên iPhone màn thấp.
    .safeAreaInset(edge: .bottom) {
      if let current = cards.first, !revealed, !meaning(of: current).isEmpty {
        typingActions(current.card.lemma)
      }
    }
    .background(DesignTokens.Color.background)
    .navigationTitle("review.title")
    .navigationBarTitleDisplayMode(.inline)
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

  private var progress: String {
    LocalizedKey("review.progress").text
      .replacingOccurrences(of: "{current}", with: String(total - cards.count + 1))
      .replacingOccurrences(of: "{total}", with: String(total))
  }

  /// Nghĩa dùng để gợi nhớ khi gõ đáp án. Rỗng thì lật thẻ như thường.
  private func meaning(of review: Components.Schemas.DueReview) -> String {
    guard review.card.cardType == .MEANING else { return "" }
    return review.card.meaningVi?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
  }

  private func typingActions(_ lemma: String) -> some View {
    let skip = Button("review.skip") {
      revealed = true
      let spoken = LocalizedKey("review.skipped").text + " " + lemma
      AccessibilityNotification.Announcement(spoken).post()
    }
    .buttonStyle(.bordered)
    let submit = Button("review.check") { check(lemma) }
      .buttonStyle(.borderedProminent)
      .disabled(draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
    // Chữ lớn không vừa một hàng thì xếp dọc.
    return ViewThatFits(in: .horizontal) {
      HStack(spacing: DesignTokens.Spacing.sm) { skip; submit }.fixedSize()
      VStack(spacing: DesignTokens.Spacing.xs) { submit; skip }
    }
    .controlSize(.large)
    .padding(DesignTokens.Spacing.sm)
    .frame(maxWidth: .infinity)
    .background(DesignTokens.Color.background)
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
    do {
      cards = try await repository.dueReviews()
      total = cards.count
    }
    catch { failure = "vocab.loadError" }
  }

  private func submit(_ input: Input) async {
    busy = true
    failure = nil
    defer { busy = false }
    do {
      try await repository.submitReview(input)
      pending = nil
      reviewed = true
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
