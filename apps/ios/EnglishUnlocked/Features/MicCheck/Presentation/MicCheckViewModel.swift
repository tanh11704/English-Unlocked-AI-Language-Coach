import Foundation
import Observation

enum MicCheckState: Equatable {
  case intro
  case requesting
  case denied
  case busy
  case ready
  case recording(seconds: Int)
  case stopped(autoStopped: Bool)
  case interrupted
  case inputLost
}

enum MicCheckNotice: Equatable {
  case deleted
  case playbackStopped
}

/// Thử micro: xin quyền, ghi tối đa 15 giây, nghe lại, xóa.
/// Bản ghi chỉ nằm trong thư mục tạm của máy, rời màn hình là xóa. Không upload, không log.
@MainActor
@Observable
final class MicCheckViewModel {
  static let maxSeconds = 15

  private(set) var state: MicCheckState = .intro
  private(set) var isPlaying = false
  private(set) var notice: MicCheckNotice?
  private var recordingURL: URL?
  /// Tăng mỗi lần rời màn hình để bỏ kết quả của thao tác bất đồng bộ đã cũ.
  private var visit = 0
  var hasRecording: Bool { recordingURL != nil && !isRecording }

  private let permission: MicPermissionProviding
  private let recorder: AudioRecording
  private let player: AudioPlaying
  private let ticker: SecondTicker
  private let directory: URL

  private var isRecording: Bool {
    if case .recording = state { return true }
    return false
  }

  init(
    permission: MicPermissionProviding,
    recorder: AudioRecording,
    player: AudioPlaying,
    ticker: SecondTicker,
    directory: URL = FileManager.default.temporaryDirectory
  ) {
    self.permission = permission
    self.recorder = recorder
    self.player = player
    self.ticker = ticker
    self.directory = directory
    recorder.onInterrupted = { [weak self] in self?.interrupted(.interrupted) }
    recorder.onInputLost = { [weak self] in self?.interrupted(.inputLost) }
    player.onFinished = { [weak self] in self?.isPlaying = false }
    // Bản ghi vẫn còn, người học chạm Nghe lại để nghe từ đầu.
    player.onInterrupted = { [weak self] in
      guard let self, self.isPlaying else { return }
      self.isPlaying = false
      self.notice = .playbackStopped
    }
  }

  /// Mở màn hình: dọn bản ghi sót lại (ví dụ app bị tắt khi đang ghi) rồi đọc quyền micro.
  func onAppear() {
    removeLeftoverRecordings()
    refreshPermissionState()
  }

  private func refreshPermissionState() {
    switch permission.current {
    case .undetermined: state = .intro
    case .granted: state = .ready
    case .denied: state = .denied
    }
  }

  func allow() async {
    let visit = self.visit
    state = .requesting
    let granted = await permission.request()
    // Người học đã rời màn hình trong lúc hộp thoại đang mở.
    guard visit == self.visit else { return }
    state = granted ? .ready : .denied
  }

  /// Sau khi người học bật lại quyền trong Cài đặt, hoặc khi micro hết bận.
  func retry() {
    refreshPermissionState()
  }

  func startRecording() {
    stopPlayback()
    discardRecording()
    notice = nil
    let url = directory.appendingPathComponent("mic-check-\(UUID().uuidString).m4a")
    do {
      try recorder.start(to: url)
    } catch {
      state = .busy
      return
    }
    recordingURL = url
    state = .recording(seconds: 0)
    ticker.start { [weak self] in self?.tick() }
  }

  func stopRecording() {
    finishRecording(autoStopped: false)
  }

  func play() {
    guard hasRecording, let recordingURL else { return }
    notice = nil
    do {
      try player.play(recordingURL)
      isPlaying = true
    } catch {
      isPlaying = false
    }
  }

  func delete() {
    stopPlayback()
    discardRecording()
    notice = .deleted
    state = .ready
  }

  /// Rời màn hình, chuyển tab hoặc đưa app xuống nền: dừng ghi, tắt micro, xóa bản ghi.
  func leave() {
    if isRecording {
      ticker.stop()
      recorder.stop()
    }
    stopPlayback()
    discardRecording()
    notice = nil
    visit += 1
    refreshPermissionState()
  }

  private func tick() {
    guard case .recording(let seconds) = state else { return }
    let next = seconds + 1
    if next >= Self.maxSeconds {
      finishRecording(autoStopped: true)
    } else {
      state = .recording(seconds: next)
    }
  }

  private func finishRecording(autoStopped: Bool) {
    guard isRecording else { return }
    ticker.stop()
    recorder.stop()
    state = .stopped(autoStopped: autoStopped)
  }

  /// Cuộc gọi, Siri, báo thức hoặc mất micro/tai nghe: bỏ phần đã ghi.
  private func interrupted(_ reason: MicCheckState) {
    guard isRecording else { return }
    ticker.stop()
    recorder.stop()
    state = reason
    discardRecording()
  }

  private func removeLeftoverRecordings() {
    let files =
      (try? FileManager.default.contentsOfDirectory(at: directory, includingPropertiesForKeys: nil))
      ?? []
    for file in files
    where file.lastPathComponent.hasPrefix("mic-check-") && file.pathExtension == "m4a" {
      if file.standardizedFileURL != recordingURL?.standardizedFileURL {
        try? FileManager.default.removeItem(at: file)
      }
    }
  }

  private func stopPlayback() {
    if isPlaying { player.stop() }
    isPlaying = false
  }

  private func discardRecording() {
    if let recordingURL { try? FileManager.default.removeItem(at: recordingURL) }
    recordingURL = nil
  }
}
