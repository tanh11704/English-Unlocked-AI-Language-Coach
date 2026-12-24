import AVFoundation
import Foundation
import UIKit

struct SystemMicPermission: MicPermissionProviding {
  var current: MicPermission {
    switch AVAudioApplication.shared.recordPermission {
    case .granted: .granted
    case .denied: .denied
    default: .undetermined
    }
  }

  func request() async -> Bool {
    await AVAudioApplication.requestRecordPermission()
  }
}

/// Phân biệt mất thiết bị thu âm với chỉ mất thiết bị phát (ví dụ tắt loa Bluetooth).
enum AudioRouteChange {
  /// `previous`, `current`: `uid` của các input trong route trước và sau khi đổi.
  static func lostInput(previous: Set<String>, current: Set<String>) -> Bool {
    !previous.isSubset(of: current)
  }

  static func lostInput(_ note: Notification) -> Bool {
    guard isOldDeviceUnavailable(note) else { return false }
    let key = AVAudioSessionRouteChangePreviousRouteKey
    let previous = note.userInfo?[key] as? AVAudioSessionRouteDescription
    return lostInput(
      previous: Set(previous?.inputs.map(\.uid) ?? []),
      current: Set(AVAudioSession.sharedInstance().currentRoute.inputs.map(\.uid)))
  }

  static func isInterruptionBegan(_ note: Notification) -> Bool {
    let raw = note.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt
    return raw == AVAudioSession.InterruptionType.began.rawValue
  }

  static func isOldDeviceUnavailable(_ note: Notification) -> Bool {
    let raw = note.userInfo?[AVAudioSessionRouteChangeReasonKey] as? UInt
    return raw == AVAudioSession.RouteChangeReason.oldDeviceUnavailable.rawValue
  }

  static func deactivate() {
    try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
  }
}

/// Quan sát AVAudioSession: gọi `onInterruption` khi hệ thống bắt đầu ngắt âm thanh (cuộc gọi, Siri, báo thức) và
/// `onRouteLost` khi route đổi mà `routeLost` trả true. Tách riêng để test bằng NotificationCenter giả.
///
/// routeChange được xử lý ngay trên thread hệ thống post notification: `onRouteLostImmediately` chạy ở đó (phải an
/// toàn luồng), rồi `onRouteLost` chạy trên main. Post từ main thì chạy luôn, không đợi vòng sau.
@MainActor
final class AudioSessionMonitor {
  private let center: NotificationCenter
  private nonisolated(unsafe) var observers: [NSObjectProtocol] = []

  init(
    center: NotificationCenter = .default,
    session: AVAudioSession = .sharedInstance(),
    routeLost: @escaping @Sendable (Notification) -> Bool,
    onRouteLostImmediately: (@Sendable () -> Void)? = nil,
    onInterruption: @escaping @MainActor () -> Void,
    onRouteLost: @escaping @MainActor @Sendable () -> Void
  ) {
    self.center = center
    observers.append(
      center.addObserver(
        forName: AVAudioSession.interruptionNotification, object: session, queue: .main
      ) { note in
        guard AudioRouteChange.isInterruptionBegan(note) else { return }
        MainActor.assumeIsolated { onInterruption() }
      })
    observers.append(
      center.addObserver(
        forName: AVAudioSession.routeChangeNotification, object: session, queue: nil
      ) { note in
        guard routeLost(note) else { return }
        onRouteLostImmediately?()
        if Thread.isMainThread {
          MainActor.assumeIsolated { onRouteLost() }
        } else {
          DispatchQueue.main.async { onRouteLost() }
        }
      })
  }

  deinit {
    observers.forEach(center.removeObserver)
  }
}

/// Ghi AAC vào file cục bộ. Cuộc gọi, Siri, báo thức báo `onInterrupted`; mất micro hoặc tai nghe báo `onInputLost`.
@MainActor
final class SystemAudioRecorder: NSObject, AudioRecording {
  var onInterrupted: (() -> Void)?
  var onInputLost: (() -> Void)?
  private var recorder: AVAudioRecorder?
  private var monitor: AudioSessionMonitor?

  override init() {
    super.init()
    monitor = AudioSessionMonitor(
      routeLost: AudioRouteChange.lostInput,
      onInterruption: { [weak self] in self?.interruptIfRecording() },
      onRouteLost: { [weak self] in self?.inputLostIfRecording() })
  }

  func start(to url: URL) throws {
    let session = AVAudioSession.sharedInstance()
    try session.setCategory(
      .playAndRecord, mode: .default, options: [.defaultToSpeaker, .allowBluetoothHFP])
    try session.setActive(true)
    let settings: [String: Any] = [
      AVFormatIDKey: kAudioFormatMPEG4AAC,
      AVSampleRateKey: 44_100,
      AVNumberOfChannelsKey: 1,
      AVEncoderAudioQualityKey: AVAudioQuality.medium.rawValue,
    ]
    do {
      let recorder = try AVAudioRecorder(url: url, settings: settings)
      guard recorder.record() else { throw CocoaError(.fileWriteUnknown) }
      self.recorder = recorder
    } catch {
      AudioRouteChange.deactivate()
      throw error
    }
  }

  func stop() {
    recorder?.stop()
    recorder = nil
    AudioRouteChange.deactivate()
  }

  private func interruptIfRecording() {
    guard recorder != nil else { return }
    onInterrupted?()
  }

  private func inputLostIfRecording() {
    guard recorder != nil else { return }
    onInputLost?()
  }
}

/// Phần AVAudioPlayer mà SystemAudioPlayer dùng. Tách ra để test đi qua SystemAudioPlayer thật mà không phát âm thanh.
protocol PlaybackHandle: AnyObject {
  func play() -> Bool
  func pause()
  func stop()
}

extension AVAudioPlayer: PlaybackHandle {}

/// Giữ player đang phát. Mọi lời gọi vào player đi qua một lock, vì lời pause khi rút tai nghe chạy trên thread
/// của notification, còn play/stop chạy trên main; nhờ vậy không có hai lời gọi đồng thời vào AVAudioPlayer.
private final class PlaybackGate: @unchecked Sendable {
  private let lock = NSLock()
  private var handle: PlaybackHandle?

  func start(_ player: PlaybackHandle) -> Bool {
    lock.withLock {
      guard player.play() else { return false }
      handle = player
      return true
    }
  }

  /// Chạy trên thread bất kỳ. Không xóa `handle`: main vẫn cần stop và báo cho UI.
  func pauseNow() {
    lock.withLock { handle?.pause() }
  }

  /// Trả về true nếu có player đang giữ (đã stop và bỏ đi).
  @discardableResult
  func stop() -> Bool {
    lock.withLock {
      guard let handle else { return false }
      handle.stop()
      self.handle = nil
      return true
    }
  }

  var isActive: Bool { lock.withLock { handle != nil } }

  /// Bỏ player nếu đúng là player `id` (phát xong tự nhiên, không cần stop).
  func clearIfCurrent(_ id: ObjectIdentifier) -> Bool {
    lock.withLock {
      guard let handle, ObjectIdentifier(handle) == id else { return false }
      self.handle = nil
      return true
    }
  }

  func isCurrent(_ id: ObjectIdentifier) -> Bool {
    lock.withLock { handle.map { ObjectIdentifier($0) == id } ?? false }
  }
}

/// Phát qua tai nghe đang đeo, nếu không thì loa ngoài, kể cả khi bật gạt im lặng.
///
/// Cuộc gọi, Siri, báo thức: hệ thống tạm dừng phát, ta dừng hẳn và báo `onInterrupted`.
/// Rút tai nghe hoặc tai nghe Bluetooth mất kết nối: AVAudioPlayer KHÔNG tự dừng mà chuyển sang loa ngoài, nên
/// pause ngay trên thread của notification rồi mới dừng hẳn và báo `onInterrupted` trên main. Cách này giảm độ trễ
/// nhưng không bảo đảm 0 ms tiếng lọt ra loa; cần kiểm bằng video trên máy thật.
@MainActor
final class SystemAudioPlayer: NSObject, AudioPlaying, AVAudioPlayerDelegate {
  typealias MakePlayer = @MainActor (URL, AVAudioPlayerDelegate) throws -> PlaybackHandle

  var onFinished: (() -> Void)?
  var onInterrupted: (() -> Void)?
  /// Đang đeo tai nghe (có dây hoặc Bluetooth/AirPods) thì phát qua tai nghe; không đeo thì ra loa ngoài.
  static let categoryOptions: AVAudioSession.CategoryOptions = [
    .defaultToSpeaker, .allowBluetoothA2DP,
  ]

  private let gate = PlaybackGate()
  private var monitor: AudioSessionMonitor?
  private let makePlayer: MakePlayer
  private let activateSession: @MainActor () throws -> Void
  private let deactivateSession: @MainActor () -> Void

  init(
    center: NotificationCenter = .default,
    session: AVAudioSession = .sharedInstance(),
    makePlayer: @escaping MakePlayer = SystemAudioPlayer.makeAVAudioPlayer,
    activateSession: @escaping @MainActor () throws -> Void = SystemAudioPlayer
      .activatePlaybackSession,
    deactivateSession: @escaping @MainActor () -> Void = AudioRouteChange.deactivate
  ) {
    self.makePlayer = makePlayer
    self.activateSession = activateSession
    self.deactivateSession = deactivateSession
    super.init()
    let gate = gate
    monitor = AudioSessionMonitor(
      center: center,
      session: session,
      routeLost: AudioRouteChange.isOldDeviceUnavailable,
      onRouteLostImmediately: { gate.pauseNow() },
      onInterruption: { [weak self] in self?.interruptIfPlaying() },
      onRouteLost: { [weak self] in self?.interruptIfPlaying() })
  }

  static func makeAVAudioPlayer(_ url: URL, _ delegate: AVAudioPlayerDelegate) throws
    -> PlaybackHandle
  {
    let player = try AVAudioPlayer(contentsOf: url)
    player.delegate = delegate
    return player
  }

  static func activatePlaybackSession() throws {
    let session = AVAudioSession.sharedInstance()
    try session.setCategory(.playAndRecord, mode: .default, options: categoryOptions)
    try session.setActive(true)
  }

  func play(_ url: URL) throws {
    try activateSession()
    do {
      let player = try makePlayer(url, self)
      guard gate.start(player) else { throw CocoaError(.fileReadUnknown) }
    } catch {
      deactivateSession()
      throw error
    }
  }

  func stop() {
    guard gate.stop() else { return }
    deactivateSession()
  }

  private func interruptIfPlaying() {
    guard gate.isActive else { return }
    stop()
    onInterrupted?()
  }

  /// Chỉ xử lý player hiện tại: Task này có thể chạy sau khi người học đã chạm Ghi lại, khi đó không được
  /// tắt audio session đang dùng để ghi.
  nonisolated func audioPlayerDidFinishPlaying(_ player: AVAudioPlayer, successfully flag: Bool) {
    let finished = ObjectIdentifier(player)
    Task { @MainActor in
      guard self.gate.clearIfCurrent(finished) else { return }
      self.deactivateSession()
      self.onFinished?()
    }
  }

  /// File hỏng giữa chừng: dừng như bị ngắt để nút Nghe lại không bị khóa.
  nonisolated func audioPlayerDecodeErrorDidOccur(_ player: AVAudioPlayer, error: Error?) {
    let failed = ObjectIdentifier(player)
    Task { @MainActor in
      guard self.gate.isCurrent(failed) else { return }
      self.interruptIfPlaying()
    }
  }
}

@MainActor
final class TaskSecondTicker: SecondTicker {
  private var task: Task<Void, Never>?

  func start(_ tick: @escaping @MainActor () -> Void) {
    task?.cancel()
    task = Task { @MainActor in
      while !Task.isCancelled {
        try? await Task.sleep(for: .seconds(1))
        guard !Task.isCancelled else { return }
        tick()
      }
    }
  }

  func stop() {
    task?.cancel()
    task = nil
  }
}
