import SwiftUI
import UIKit

/// Tạo recorder và player khi màn hình hiện ra, không tạo lại mỗi lần màn cha render lại NavigationLink.
struct MicCheckScreen: View {
  @State private var model: MicCheckViewModel?

  var body: some View {
    Group {
      if let model {
        MicCheckView(model: model)
      } else {
        Color.clear
      }
    }
    .onAppear {
      if model == nil {
        model = MicCheckViewModel(
          permission: SystemMicPermission(),
          recorder: SystemAudioRecorder(),
          player: SystemAudioPlayer(),
          ticker: TaskSecondTicker())
      }
    }
  }
}

struct MicCheckView: View {
  let model: MicCheckViewModel
  @Environment(\.scenePhase) private var scenePhase
  @Environment(\.openURL) private var openURL

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: DesignTokens.Spacing.md) {
        content
        if model.hasRecording || model.notice != nil {
          Text("micCheck.localOnly")
            .font(DesignTokens.Typography.caption)
            .foregroundStyle(DesignTokens.Color.mutedForeground)
        }
      }
      .frame(maxWidth: .infinity, alignment: .leading)
      .padding(DesignTokens.Spacing.lg)
    }
    .background(DesignTokens.Color.background)
    .navigationTitle(Text("micCheck.title"))
    .onAppear(perform: model.onAppear)
    .onDisappear(perform: model.leave)
    .onChange(of: scenePhase) { _, phase in
      switch phase {
      case .background: model.leave()
      case .active: if model.state == .denied || model.state == .busy { model.retry() }
      default: break
      }
    }
    .onChange(of: model.state) { _, state in announce(state) }
    .onChange(of: model.notice) { _, notice in
      switch notice {
      case .deleted: post("micCheck.deleted")
      case .playbackStopped: post("micCheck.playbackStopped")
      case nil: break
      }
    }
  }

  @ViewBuilder
  private var content: some View {
    switch model.state {
    case .intro:
      paragraph("micCheck.intro")
      primary("micCheck.allow") { Task { await model.allow() } }
    case .requesting:
      paragraph("micCheck.requesting")
    case .denied:
      title("micCheck.deniedTitle")
      paragraph("micCheck.deniedBody")
      primary("micCheck.openSettings") {
        if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
      }
      secondary("micCheck.retry", action: model.retry)
      paragraph("micCheck.otherParts")
    case .busy:
      title("micCheck.busyTitle")
      paragraph("micCheck.busyBody")
      primary("micCheck.retry", action: model.retry)
    case .ready:
      prompt
      if model.notice == .deleted { paragraph("micCheck.deleted") }
      primary("micCheck.start", action: model.startRecording)
    case .recording(let seconds):
      prompt
      Text(
        String(
          format: LocalizedKey("micCheck.recording").text, clock(seconds),
          clock(MicCheckViewModel.maxSeconds))
      )
      .font(DesignTokens.Typography.headline.monospacedDigit())
      .foregroundStyle(DesignTokens.Color.foreground)
      .accessibilityHidden(true)  // Không đọc từng giây; thông báo lúc bắt đầu và dừng.
      primary("micCheck.stop", action: model.stopRecording)
    case .stopped(let autoStopped):
      if autoStopped {
        paragraph(
          String(format: LocalizedKey("micCheck.autoStopped").text, MicCheckViewModel.maxSeconds))
      } else {
        paragraph(LocalizedKey("micCheck.stopped").text)
      }
      if model.notice == .playbackStopped { paragraph("micCheck.playbackStopped") }
      playback
    case .interrupted:
      paragraph("micCheck.interrupted")
      primary("micCheck.again", action: model.startRecording)
    case .inputLost:
      paragraph("micCheck.inputLost")
      primary("micCheck.again", action: model.startRecording)
    }
  }

  private var prompt: some View {
    VStack(alignment: .leading, spacing: DesignTokens.Spacing.xs) {
      paragraph("micCheck.instruction")
      // Câu mẫu là nội dung học tiếng Anh, giữ nguyên ở mọi ngôn ngữ giao diện.
      Text(verbatim: MicCheckContent.samplePrompt)
        .font(DesignTokens.Typography.title)
        .foregroundStyle(DesignTokens.Color.foreground)
        .accessibilityRepresentation { EnglishSpeechLabel() }
      paragraph("micCheck.blankHint")
        .accessibilityLabel(Text("micCheck.blankHintSpoken"))
      paragraph("micCheck.anyLanguage")
    }
  }

  @ViewBuilder
  private var playback: some View {
    primary("micCheck.play", action: model.play)
      .disabled(model.isPlaying)
    secondary("micCheck.again", action: model.startRecording)
    secondary("micCheck.delete", action: model.delete)
  }

  private func title(_ key: LocalizedStringKey) -> some View {
    Text(key)
      .font(DesignTokens.Typography.headline)
      .foregroundStyle(DesignTokens.Color.foreground)
      .accessibilityAddTraits(.isHeader)
  }

  private func paragraph(_ key: LocalizedStringKey) -> some View {
    Text(key)
      .font(DesignTokens.Typography.body)
      .foregroundStyle(DesignTokens.Color.foreground)
      .fixedSize(horizontal: false, vertical: true)
  }

  private func paragraph(_ text: String) -> some View {
    Text(verbatim: text)
      .font(DesignTokens.Typography.body)
      .foregroundStyle(DesignTokens.Color.foreground)
      .fixedSize(horizontal: false, vertical: true)
  }

  private func primary(_ key: LocalizedStringKey, action: @escaping () -> Void) -> some View {
    Button(action: action) {
      Text(key).font(DesignTokens.Typography.headline).frame(maxWidth: .infinity, minHeight: 44)
    }
    .buttonStyle(.borderedProminent)
  }

  private func secondary(_ key: LocalizedStringKey, action: @escaping () -> Void) -> some View {
    Button(action: action) {
      Text(key).font(DesignTokens.Typography.headline).frame(maxWidth: .infinity, minHeight: 44)
    }
    .buttonStyle(.bordered)
  }

  private func clock(_ seconds: Int) -> String {
    String(format: "%d:%02d", seconds / 60, seconds % 60)
  }

  private func announce(_ state: MicCheckState) {
    switch state {
    case .recording(seconds: 0): post("micCheck.recordingStarted")
    case .stopped(autoStopped: true):
      post(
        String(format: LocalizedKey("micCheck.autoStopped").text, MicCheckViewModel.maxSeconds),
        raw: true)
    case .stopped(autoStopped: false): post("micCheck.stopped")
    case .interrupted: post("micCheck.interrupted")
    case .inputLost: post("micCheck.inputLost")
    default: break
    }
  }

  private func post(_ keyOrText: String, raw: Bool = false) {
    let text = raw ? keyOrText : LocalizedKey(keyOrText).text
    AccessibilityNotification.Announcement(text).post()
  }
}

/// Phần tử VoiceOver cho câu mẫu: đọc "Hello, my name is" bằng giọng tiếng Anh, không đọc dấu "…".
private struct EnglishSpeechLabel: UIViewRepresentable {
  func makeUIView(context: Context) -> UILabel {
    let label = UILabel()
    label.text = MicCheckContent.samplePrompt
    label.accessibilityAttributedLabel = MicCheckContent.samplePromptAccessibilityLabel
    label.accessibilityLanguage = MicCheckContent.speechLanguage
    return label
  }

  func updateUIView(_ label: UILabel, context: Context) {}
}
