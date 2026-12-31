import SwiftUI

struct MainTabView: View {
  let environment: AppEnvironment
  @State private var selection: AppTab = .home

  var body: some View {
    TabView(selection: $selection) {
      ForEach(AppTab.allCases) { tab in
        NavigationStack {
          content(for: tab)
            .navigationTitle(Text(LocalizedStringKey(tab.titleKey)))
        }
        .tabItem {
          Label(LocalizedStringKey(tab.titleKey), systemImage: tab.systemImage)
        }
        .tag(tab)
      }
    }
  }

  @ViewBuilder
  private func content(for tab: AppTab) -> some View {
    switch tab {
    case .learn:
      VocabularyScreen(repository: environment.vocabulary)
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
      VStack(alignment: .leading, spacing: DesignTokens.Spacing.sm) {
        Text("comingSoon.title")
          .font(DesignTokens.Typography.headline)
          .foregroundStyle(DesignTokens.Color.foreground)
        Text(LocalizedStringKey(bodyKey))
          .font(DesignTokens.Typography.body)
          .foregroundStyle(DesignTokens.Color.mutedForeground)
      }
      .frame(maxWidth: .infinity, alignment: .leading)
      .padding(DesignTokens.Spacing.lg)
    }
    .background(DesignTokens.Color.background)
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
