import Foundation

@testable import EnglishUnlocked

final class FakePermission: MicPermissionProviding, @unchecked Sendable {
  private let lock = NSLock()
  private var _current: MicPermission
  private let answer: Bool
  var current: MicPermission { lock.withLock { _current } }

  init(_ current: MicPermission, answer: Bool = true) {
    _current = current
    self.answer = answer
  }

  func set(_ value: MicPermission) { lock.withLock { _current = value } }

  func request() async -> Bool {
    lock.withLock { _current = answer ? .granted : .denied }
    return answer
  }
}

@MainActor
final class FakeRecorder: AudioRecording {
  var onInterrupted: (() -> Void)?
  var onInputLost: (() -> Void)?
  var startError: Error?
  private(set) var startedURL: URL?
  private(set) var stopCount = 0

  func start(to url: URL) throws {
    if let startError { throw startError }
    startedURL = url
    FileManager.default.createFile(atPath: url.path, contents: Data([1, 2, 3]))
  }

  func stop() { stopCount += 1 }
}

@MainActor
final class FakePlayer: AudioPlaying {
  var onFinished: (() -> Void)?
  var onInterrupted: (() -> Void)?
  private(set) var playedURL: URL?
  private(set) var stopCount = 0

  func play(_ url: URL) throws { playedURL = url }
  func stop() { stopCount += 1 }
}

@MainActor
final class ManualTicker: SecondTicker {
  private var tick: (@MainActor () -> Void)?
  private(set) var isRunning = false

  func start(_ tick: @escaping @MainActor () -> Void) {
    self.tick = tick
    isRunning = true
  }

  func stop() {
    tick = nil
    isRunning = false
  }

  func fire(_ times: Int = 1) {
    for _ in 0..<times { tick?() }
  }
}

/// Hộp thoại xin quyền đang mở cho tới khi test gọi `answer`.
final class PendingPermission: MicPermissionProviding, @unchecked Sendable {
  private let lock = NSLock()
  private var continuation: CheckedContinuation<Bool, Never>?
  private var isAsked = false
  var current: MicPermission { .undetermined }
  var asked: Bool { lock.withLock { isAsked } }

  func request() async -> Bool {
    await withCheckedContinuation { continuation in
      lock.withLock {
        self.continuation = continuation
        isAsked = true
      }
    }
  }

  func answer(_ granted: Bool) {
    lock.withLock {
      continuation?.resume(returning: granted)
      continuation = nil
    }
  }
}
