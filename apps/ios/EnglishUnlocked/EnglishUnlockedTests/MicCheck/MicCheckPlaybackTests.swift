import XCTest

@testable import EnglishUnlocked

/// /verify EUALC-123 lần 2: gián đoạn khi đang nghe lại không được khóa nút Nghe lại.
@MainActor
final class MicCheckPlaybackTests: XCTestCase {
  private var directory: URL!

  override func setUp() async throws {
    directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
    try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
  }

  override func tearDown() async throws {
    try? FileManager.default.removeItem(at: directory)
  }

  func test_playbackInterrupted_allowsPlayAgain_andKeepsRecording() {
    let player = FakePlayer()
    let sut = MicCheckViewModel(
      permission: FakePermission(.granted), recorder: FakeRecorder(), player: player,
      ticker: ManualTicker(), directory: directory)
    sut.onAppear()
    sut.startRecording()
    sut.stopRecording()
    sut.play()
    XCTAssertTrue(sut.isPlaying)

    player.onInterrupted?()

    XCTAssertFalse(sut.isPlaying)
    XCTAssertTrue(sut.hasRecording)
    XCTAssertEqual(sut.state, .stopped(autoStopped: false))
  }

  /// N6: VoiceOver và màn hình báo đã dừng phát, bản ghi vẫn còn.
  func test_playbackInterrupted_showsNotice_clearedWhenPlayingAgain() {
    let player = FakePlayer()
    let sut = MicCheckViewModel(
      permission: FakePermission(.granted), recorder: FakeRecorder(), player: player,
      ticker: ManualTicker(), directory: directory)
    sut.onAppear()
    sut.startRecording()
    sut.stopRecording()
    sut.play()

    player.onInterrupted?()
    XCTAssertEqual(sut.notice, .playbackStopped)

    sut.play()
    XCTAssertNil(sut.notice)
  }

  func test_routeChange_onlyOutputLost_isNotInputLost() {
    // Tắt loa Bluetooth khi đang ghi bằng micro của máy.
    XCTAssertFalse(
      AudioRouteChange.lostInput(previous: ["built-in-mic"], current: ["built-in-mic"]))
  }

  func test_routeChange_headsetMicRemoved_isInputLost() {
    XCTAssertTrue(
      AudioRouteChange.lostInput(previous: ["headset-mic"], current: ["built-in-mic"]))
  }
}
