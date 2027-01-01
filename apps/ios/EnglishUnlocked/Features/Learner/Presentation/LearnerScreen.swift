import SwiftUI

struct LearnerScreen: View {
  let repository: LearnerRepository
  @State private var draft = LearnerDraft()
  @State private var loaded = false
  @State private var loadFailed = false
  @State private var saving = false
  @State private var message: LocalizedKey?

  var body: some View {
    Form {
      if loaded {
        Section("learner.goals") {
          goal("CONVERSATION", "learner.conversation")
          goal("INTERVIEW", "learner.interview")
          ForEach(draft.profile.goals.filter { !["CONVERSATION", "INTERVIEW"].contains($0) }, id: \.self) {
            Text(verbatim: $0)
          }
        }
        Section {
          LazyVGrid(columns: [GridItem(.adaptive(minimum: 64))]) {
            ForEach([20, 30, 60, 90], id: \.self) { value in
              Button(String(value)) { draft.minutes = String(value) }
                .buttonStyle(.bordered)
                .tint(draft.minutes == String(value) ? DesignTokens.Color.primary : .secondary)
                .accessibilityAddTraits(draft.minutes == String(value) ? .isSelected : [])
            }
          }
          TextField("learner.minutes", text: $draft.minutes).keyboardType(.numberPad)
        } header: {
          Text("learner.minutes")
        } footer: {
          Text("learner.hint")
        }
        Section {
          Picker("learner.personality", selection: $draft.personality) {
            ForEach(LearningProfile.personalityIdPayload.allCases, id: \.self) { style in
              Text(LocalizedStringKey("learner." + style.rawValue)).tag(style)
            }
          }
          Picker("learner.roast", selection: $draft.roastLevel) {
            ForEach(0...3, id: \.self) { level in
              Text(LocalizedStringKey("learner.level" + String(level))).tag(level)
            }
          }
          VStack(alignment: .leading, spacing: DesignTokens.Spacing.sm) {
            Text("learner.preview").font(DesignTokens.Typography.headline).accessibilityAddTraits(.isHeader)
            caption("learner.sampleLabel")
            english(String(localized: "preview.sample"))
            caption("learner.correctionLabel")
            english(String(localized: "preview.correction")).bold()
            Text(feedback).accessibilityIdentifier("preview.feedback")
          }
          .font(DesignTokens.Typography.body)
          .foregroundStyle(DesignTokens.Color.foreground)
        } footer: {
          Text("learner.roastHint")
        }
        Section {
          TextField("learner.profession", text: $draft.profession)
          TextField("learner.stack", text: $draft.stack)
        } footer: {
          Text("learner.example")
        }
        Section {
          if draft.profile.sourceLanguage == "vi" && draft.profile.targetLanguage == "en" {
            Text("learner.languages")
          } else {
            Text(verbatim: [draft.profile.sourceLanguage, draft.profile.targetLanguage].joined(separator: " → "))
          }
          Picker("learner.accent", selection: $draft.profile.locale) {
            if draft.profile.targetLanguage == "en" {
              Text("learner.us").tag("en-US")
              Text("learner.uk").tag("en-GB")
            }
            if draft.profile.targetLanguage != "en" || !["en-US", "en-GB"].contains(draft.profile.locale) {
              Text(verbatim: draft.profile.locale).tag(draft.profile.locale)
            }
          }
        }
        Section {
          Button { Task { await save() } } label: {
            if saving { ProgressView("learner.saving") } else { Text("learner.save") }
          }
          if let message { Text(message) }
        }
      } else if loadFailed {
        Text("learner.loadError")
        Button("learner.retry") { Task { await load() } }
      } else {
        ProgressView("learner.loading")
      }
    }
    .disabled(saving)
    .navigationTitle("learner.title")
    .scrollDismissesKeyboard(.interactively)
    .task { if !loaded { await load() } }
    .onChange(of: draft) { message = nil }
    .onChange(of: message) {
      if let message { AccessibilityNotification.Announcement(message.text).post() }
    }
  }

  private func caption(_ key: LocalizedStringKey) -> some View {
    Text(key).font(DesignTokens.Typography.callout).foregroundStyle(DesignTokens.Color.mutedForeground)
  }

  /// Câu tiếng Anh được VoiceOver đọc bằng giọng Anh.
  private func english(_ sentence: String) -> some View {
    Text(verbatim: sentence).accessibilityRepresentation { EnglishSpeechLabel(spoken: sentence) }
  }

  private var feedback: String {
    let style = draft.personality
    var lines = [NSLocalizedString("preview." + style.rawValue, comment: "")]
    if style != .HR_RECRUITER && style != .IELTS_EXAMINER && draft.roastLevel > 0 {
      lines.append(NSLocalizedString("preview.joke" + String(draft.roastLevel), comment: ""))
    }
    return lines.joined(separator: "\n")
  }

  private func goal(_ code: String, _ title: LocalizedStringKey) -> some View {
    Toggle(title, isOn: Binding(
      get: { draft.profile.goals.contains(code) },
      set: { selected in
        draft.profile.goals.removeAll { $0 == code }
        if selected { draft.profile.goals.append(code) }
      }))
  }

  private func load() async {
    loadFailed = false
    do {
      draft = LearnerDraft(try await repository.load())
      loaded = true
    } catch { loadFailed = true }
  }

  private func save() async {
    guard let profile = draft.validated else {
      message = LocalizedKey("learner.invalid")
      return
    }
    saving = true
    defer { saving = false }
    do {
      try await repository.save(profile)
      message = LocalizedKey("learner.saved")
    } catch { message = LocalizedKey("learner.saveError") }
  }
}
