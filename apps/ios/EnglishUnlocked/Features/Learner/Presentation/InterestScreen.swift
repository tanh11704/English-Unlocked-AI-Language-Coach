import SwiftUI

struct InterestScreen: View {
  let repository: LearnerRepository
  let editing: Bool
  @State private var draft = InterestDraft()
  @State private var loaded = false
  @State private var failed = false
  @State private var saving = false
  @State private var message: LocalizedKey?

  var body: some View {
    Form {
      if !editing {
        Section {
          Text("interests.chatSoon")
          NavigationLink("interests.choose") {
            InterestScreen(repository: repository, editing: true)
          }
        }
      }
      if failed {
        Text("interests.loadError")
        Button("learner.retry") { Task { await load() } }
      } else if !loaded {
        ProgressView("interests.loading")
      } else if editing {
        editor
      } else {
        Section("interests.flex") {
          if let topics = draft.validated {
            ForEach(topics.tags, id: \.self) { tag in
              chip(Text(LocalizedStringKey("interests.\(tag)")))
            }
            if let text = topics.customText { chip(Text(verbatim: text)) }
          } else {
            Text("interests.empty")
          }
        }
      }
    }
    .navigationTitle(Text(editing ? LocalizedStringKey("interests.title") : LocalizedStringKey("nav.ai")))
    .disabled(saving)
    .scrollDismissesKeyboard(.interactively)
    .task { if !loaded || !editing { await load() } }
    .onChange(of: draft) { message = nil }
    .onChange(of: message) {
      if let message { AccessibilityNotification.Announcement(message.text).post() }
    }
  }

  private func chip(_ label: Text) -> some View {
    label.padding(DesignTokens.Spacing.sm)
      .background(DesignTokens.Color.primary.opacity(0.12), in: Capsule())
  }

  @ViewBuilder private var editor: some View {
    Section {
      Text("interests.hint")
      ForEach(InterestDraft.choices, id: \.self) { tag in
        Toggle(LocalizedStringKey("interests.\(tag)"), isOn: Binding(
          get: { draft.tags.contains(tag) },
          set: { selected in
            if selected { draft.tags.insert(tag) } else { draft.tags.remove(tag) }
          }))
      }
      TextField("interests.custom", text: $draft.text)
    }
    Section {
      Button { Task { await save() } } label: {
        if saving { ProgressView("learner.saving") } else { Text("interests.save") }
      }
      if let message { Text(message) }
    }
  }

  private func load() async {
    failed = false
    loaded = false
    do {
      draft = InterestDraft(try await repository.interests())
      loaded = true
    } catch { failed = true }
  }

  private func save() async {
    guard let topics = draft.validated else {
      message = LocalizedKey("interests.hint")
      return
    }
    saving = true
    defer { saving = false }
    do {
      try await repository.saveInterests(topics)
      message = LocalizedKey("interests.saved")
    } catch { message = LocalizedKey("learner.saveError") }
  }
}

/// PER-03. Chưa gắn vào màn Luyện AI, chờ màn trò chuyện (EUALC-36).
struct SeriousHelpButton: View {
  @Binding var seriousMode: Bool

  var body: some View {
    if seriousMode {
      Text("coaching.seriousOn")
    } else {
      Button("coaching.serious") {
        seriousMode = true
        AccessibilityNotification.Announcement(LocalizedKey("coaching.seriousOn").text).post()
      }
    }
  }
}
