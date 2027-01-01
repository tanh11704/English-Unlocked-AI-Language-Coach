import SwiftUI

struct MainTabView: View {
  let environment: AppEnvironment
  @State private var selection: AppTab = .home
  @State private var creatingDeck = false
  /// Đổi giá trị để đưa tab Học về danh sách bộ thẻ.
  @State private var learnRoot = 0

  var body: some View {
    TabView(selection: $selection) {
      ForEach(AppTab.allCases) { tab in
        NavigationStack {
          content(for: tab)
            .navigationTitle(Text(LocalizedStringKey(tab.titleKey)))
        }
        .id(tab == .learn ? learnRoot : 0)
        .tabItem {
          Label(LocalizedStringKey(tab.titleKey), systemImage: tab.systemImage)
        }
        .tag(tab)
      }
    }
  }

  private func openDecks() {
    learnRoot += 1
    selection = .learn
  }

  @ViewBuilder
  private func content(for tab: AppTab) -> some View {
    switch tab {
    case .home:
      HomeScreen(
        repository: environment.vocabulary,
        createDeck: {
          creatingDeck = true
          openDecks()
        },
        openDecks: openDecks)
    case .learn:
      VocabularyScreen(repository: environment.vocabulary, creatingDeck: $creatingDeck)
    case .ai:
      InterestScreen(repository: environment.learnerRepository, editing: false)
    case .profile:
      ProfileView(appState: environment.appState, repository: environment.learnerRepository)
    default:
      ComingSoonView(bodyKey: "comingSoon.\(tab.rawValue)")
    }
  }
}

/// Trang tạm, không có số liệu giả.
struct ComingSoonView: View {
  let bodyKey: String

  var body: some View {
    ScrollView {
      ComingSoonText(bodyKey: bodyKey)
        .padding(DesignTokens.Spacing.lg)
    }
    .background(DesignTokens.Color.background)
  }
}

struct ComingSoonText: View {
  let bodyKey: String

  var body: some View {
    VStack(alignment: .leading, spacing: DesignTokens.Spacing.sm) {
      Text("comingSoon.title")
        .font(DesignTokens.Typography.headline)
        .foregroundStyle(DesignTokens.Color.foreground)
      Text(LocalizedStringKey(bodyKey))
        .font(DesignTokens.Typography.body)
        .foregroundStyle(DesignTokens.Color.mutedForeground)
    }
    .frame(maxWidth: .infinity, alignment: .leading)
  }
}

struct ProfileView: View {
  let appState: AppState
  let repository: LearnerRepository

  var body: some View {
    VStack(spacing: 0) {
      DebugBanner()
      List {
        Section {
          NavigationLink {
            LearnerScreen(repository: repository)
          } label: {
            Label("learner.title", systemImage: "graduationcap")
          }
          NavigationLink {
            InterestScreen(repository: repository, editing: true)
          } label: {
            Label("interests.title", systemImage: "heart")
          }
        }
        Section {
          NavigationLink {
            MicCheckScreen()
          } label: {
            Label("comingSoon.micCheck", systemImage: "mic")
          }
        }
        Section {
          Button("profile.signOut", role: .destructive) { appState.signOut() }
        } footer: {
          // Chữ tự đủ nghĩa, không chỉ dựa vào màu. Không chuyển focus khỏi nút để chạm lại ngay.
          if appState.signOutFailed {
            Text("profile.signOutFailed")
              .font(DesignTokens.Typography.callout)
              .foregroundStyle(DesignTokens.Color.foreground)
          }
        }
      }
    }
    .onChange(of: appState.signOutFailureVersion) {
      AccessibilityNotification.Announcement(LocalizedKey("profile.signOutFailed").text).post()
    }
  }
}
