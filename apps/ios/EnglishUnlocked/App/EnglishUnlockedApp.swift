import SwiftUI

@main
struct EnglishUnlockedApp: App {
  @State private var environment = AppEnvironment()

  var body: some Scene {
    WindowGroup {
      RootView(environment: environment)
    }
  }
}

struct RootView: View {
  let environment: AppEnvironment
  @Environment(\.scenePhase) private var scenePhase

  var body: some View {
    Group {
      switch environment.appState.phase {
      case .signedIn:
        MainTabView(environment: environment)
      case .signedOut(let message):
        LoginView(model: environment.makeLoginViewModel(message: message))
      case .storageUnavailable:
        StorageUnavailableView(
          retry: environment.appState.retryStorageByUser,
          retryFailed: environment.appState.storageRetryFailed,
          retryFailureVersion: environment.appState.storageRetryFailureVersion)
      }
    }
    .tint(DesignTokens.Color.primary)
    .onChange(of: scenePhase) { _, phase in
      if phase == .active { environment.appState.retryStorage() }
    }
  }
}
