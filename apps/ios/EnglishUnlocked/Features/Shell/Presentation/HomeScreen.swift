import SwiftUI

/// Bước học kế tiếp. Lỗi tải thì mời thử lại, không suy ra là chưa có bộ thẻ.
struct HomeScreen: View {
  private enum Start { case review, create, add, failed }

  let repository: VocabularyRepository
  let createDeck: () -> Void
  let openDecks: () -> Void
  @State private var start: Start?

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: DesignTokens.Spacing.lg) {
        next
          .font(DesignTokens.Typography.body)
          .foregroundStyle(DesignTokens.Color.foreground)
        ComingSoonText(bodyKey: "comingSoon.home")
      }
      .padding(DesignTokens.Spacing.lg)
    }
    .background(DesignTokens.Color.background)
    // Chạy lại mỗi lần quay về tab này, nên thẻ vừa thêm hoặc vừa ôn được phản ánh ngay.
    .task { await load() }
  }

  @ViewBuilder
  private var next: some View {
    switch start {
    case nil:
      ProgressView("vocab.loading")
    case .review:
      NavigationLink { ReviewScreen(repository: repository) } label: { label("review.title") }
        .buttonStyle(.borderedProminent)
    case .create:
      Button(action: createDeck) { label("home.create") }.buttonStyle(.borderedProminent)
    case .add:
      Text("home.nothingDue").fixedSize(horizontal: false, vertical: true)
      Button(action: openDecks) { label("vocab.add") }.buttonStyle(.borderedProminent)
    case .failed:
      Text("vocab.loadError").fixedSize(horizontal: false, vertical: true)
      Button {
        start = nil
        Task { await load() }
      } label: { label("vocab.retry") }
      .buttonStyle(.borderedProminent)
    }
  }

  private func label(_ key: LocalizedStringKey) -> some View {
    Text(key)
      .font(DesignTokens.Typography.headline)
      .foregroundStyle(DesignTokens.Color.primaryForeground)
      .frame(maxWidth: .infinity, minHeight: 44)
  }

  private func load() async {
    do {
      let due = try await repository.dueReviews()
      let decks = try await repository.decks()
      start = !due.isEmpty ? .review : decks.isEmpty ? .create : .add
    } catch {
      // Rời tab làm task bị hủy, đó không phải lỗi tải.
      if !Task.isCancelled { start = .failed }
    }
  }
}
