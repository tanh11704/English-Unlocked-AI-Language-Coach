import AVFoundation
import XCTest

@testable import EnglishUnlocked

/// /verify EUALC-123 lần 4, mục 3: notification phải đi qua SystemAudioPlayer thật tới `onInterrupted`,
/// không chỉ qua một AudioSessionMonitor dựng riêng trong test.
@MainActor
final class SystemAudioPlayerWiringTests: XCTestCase {
  private final class FakePlayback: PlaybackHandle {
    var stopCalls = 0
    func play() -> Bool { true }
    func pause() {}
    func stop() { stopCalls += 1 }
  }

  private let session = AVAudioSession.sharedInstance()
  private var center: NotificationCenter!
  private var playback: FakePlayback!
  private var deactivations = 0
  private var interruptions = 0
  private var sut: SystemAudioPlayer!

  override func setUp() {
    center = NotificationCenter()
    playback = FakePlayback()
    deactivations = 0
    interruptions = 0
    let playback = playback!
    sut = SystemAudioPlayer(
      center: center, session: session,
      makePlayer: { _, _ in playback },
      activateSession: {},
      deactivateSession: { [unowned self] in self.deactivations += 1 })
    sut.onInterrupted = { [unowned self] in self.interruptions += 1 }
  }

  override func tearDown() {
    sut = nil
  }

  private func postRouteChange(_ reason: AVAudioSession.RouteChangeReason) {
    center.post(
      name: AVAudioSession.routeChangeNotification, object: session,
      userInfo: [AVAudioSessionRouteChangeReasonKey: reason.rawValue])
  }

  private func postInterruption(_ type: AVAudioSession.InterruptionType) {
    center.post(
      name: AVAudioSession.interruptionNotification, object: session,
      userInfo: [AVAudioSessionInterruptionTypeKey: type.rawValue])
  }

  func test_headphonesUnplugged_whilePlaying_stopsAndReportsInterrupted() throws {
    try sut.play(URL(fileURLWithPath: "/dev/null"))

    postRouteChange(.oldDeviceUnavailable)

    XCTAssertEqual(interruptions, 1)
    XCTAssertEqual(playback.stopCalls, 1)
    XCTAssertEqual(deactivations, 1)
  }

  func test_interruptionBegan_whilePlaying_stopsAndReportsInterrupted() throws {
    try sut.play(URL(fileURLWithPath: "/dev/null"))

    postInterruption(.began)

    XCTAssertEqual(interruptions, 1)
    XCTAssertEqual(playback.stopCalls, 1)
  }

  func test_notPlaying_routeChangeIsIgnored() {
    postRouteChange(.oldDeviceUnavailable)
    postInterruption(.began)

    XCTAssertEqual(interruptions, 0)
    XCTAssertEqual(playback.stopCalls, 0)
  }

  func test_newDeviceAvailable_whilePlaying_keepsPlaying() throws {
    try sut.play(URL(fileURLWithPath: "/dev/null"))

    postRouteChange(.newDeviceAvailable)

    XCTAssertEqual(interruptions, 0)
    XCTAssertEqual(playback.stopCalls, 0)
  }
}
