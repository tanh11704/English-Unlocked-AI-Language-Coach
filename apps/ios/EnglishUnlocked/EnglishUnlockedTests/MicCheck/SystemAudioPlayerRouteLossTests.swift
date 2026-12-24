import AVFoundation
import XCTest

@testable import EnglishUnlocked

/// S3 (/verify EUALC-123 lần 4): AVAudioPlayer không tự dừng khi rút tai nghe. Hệ thống post routeChange trên
/// thread riêng; phải pause ngay trên thread đó, không chờ main queue, để giảm tiếng lọt ra loa ngoài.
/// Cập nhật trạng thái và UI (`onInterrupted`) vẫn chạy trên main.
@MainActor
final class SystemAudioPlayerRouteLossTests: XCTestCase {
  /// Ghi lại thứ tự và thread của từng lời gọi. Có lock vì pause chạy ngoài main.
  private final class RecordingPlayback: PlaybackHandle, @unchecked Sendable {
    struct Call: Equatable {
      let name: String
      let onMain: Bool
    }
    private let lock = NSLock()
    private var _calls: [Call] = []
    var calls: [Call] { lock.withLock { _calls } }
    private func record(_ name: String) {
      let call = Call(name: name, onMain: Thread.isMainThread)
      lock.withLock { _calls.append(call) }
    }
    func play() -> Bool {
      record("play")
      return true
    }
    func pause() { record("pause") }
    func stop() { record("stop") }
  }

  private let session = AVAudioSession.sharedInstance()
  private var center: NotificationCenter!
  private var playback: RecordingPlayback!
  private var sut: SystemAudioPlayer!
  private var interruptedOnMain: [Bool] = []

  override func setUp() {
    center = NotificationCenter()
    playback = RecordingPlayback()
    interruptedOnMain = []
    let playback = playback!
    sut = SystemAudioPlayer(
      center: center, session: session, makePlayer: { _, _ in playback },
      activateSession: {}, deactivateSession: {})
    sut.onInterrupted = { [unowned self] in self.interruptedOnMain.append(Thread.isMainThread) }
  }

  override func tearDown() {
    sut = nil
  }

  /// Post giống hệ thống: từ một thread không phải main. Trả về các lời gọi đã xảy ra ngay khi post xong,
  /// trước khi main thread kịp xử lý gì.
  private func postFromBackground(_ reason: AVAudioSession.RouteChangeReason) -> [RecordingPlayback
    .Call]
  {
    let center = center!
    let session = session
    let playback = playback!
    let posted = expectation(description: "posted")
    nonisolated(unsafe) var snapshot: [RecordingPlayback.Call] = []
    Thread.detachNewThread {
      center.post(
        name: AVAudioSession.routeChangeNotification, object: session,
        userInfo: [AVAudioSessionRouteChangeReasonKey: reason.rawValue])
      snapshot = playback.calls
      posted.fulfill()
    }
    wait(for: [posted], timeout: 2)
    return snapshot
  }

  private func drainMain() {
    let drained = expectation(description: "main drained")
    DispatchQueue.main.async { drained.fulfill() }
    wait(for: [drained], timeout: 2)
  }

  func test_headphonesUnplugged_pausesOnPostingThread_beforeMainRuns() throws {
    try sut.play(URL(fileURLWithPath: "/dev/null"))

    let atPost = postFromBackground(.oldDeviceUnavailable)

    XCTAssertEqual(
      atPost.dropFirst().first, .init(name: "pause", onMain: false),
      "Phải pause ngay trên thread post notification")
    drainMain()
    XCTAssertEqual(playback.calls.last, .init(name: "stop", onMain: true))
    XCTAssertEqual(interruptedOnMain, [true])
  }

  func test_notPlaying_headphonesUnplugged_doesNothing() {
    _ = postFromBackground(.oldDeviceUnavailable)
    drainMain()

    XCTAssertEqual(playback.calls, [])
    XCTAssertEqual(interruptedOnMain, [])
  }

  func test_afterStop_headphonesUnplugged_doesNotTouchOldPlayer() throws {
    try sut.play(URL(fileURLWithPath: "/dev/null"))
    sut.stop()

    _ = postFromBackground(.oldDeviceUnavailable)
    drainMain()

    XCTAssertEqual(playback.calls.map(\.name), ["play", "stop"])
    XCTAssertEqual(interruptedOnMain, [])
  }

  func test_otherRouteChange_fromBackground_keepsPlaying() throws {
    try sut.play(URL(fileURLWithPath: "/dev/null"))

    _ = postFromBackground(.newDeviceAvailable)
    drainMain()

    XCTAssertEqual(playback.calls.map(\.name), ["play"])
    XCTAssertEqual(interruptedOnMain, [])
  }
}
