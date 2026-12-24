import XCTest

@testable import EnglishUnlocked

@MainActor
final class MicCheckViewModelTests: XCTestCase {
  private var directory: URL!
  private var recorder: FakeRecorder!
  private var player: FakePlayer!
  private var ticker: ManualTicker!

  override func setUp() async throws {
    directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
    try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
    recorder = FakeRecorder()
    player = FakePlayer()
    ticker = ManualTicker()
  }

  override func tearDown() async throws {
    try? FileManager.default.removeItem(at: directory)
  }

  private func makeSUT(_ permission: FakePermission) -> MicCheckViewModel {
    MicCheckViewModel(
      permission: permission, recorder: recorder, player: player, ticker: ticker,
      directory: directory)
  }

  private func recordedFileExists() -> Bool {
    recorder.startedURL.map { FileManager.default.fileExists(atPath: $0.path) } ?? false
  }

  // Slice 13: quyền micro
  func test_onAppear_reflectsPermission() {
    let undetermined = makeSUT(FakePermission(.undetermined))
    undetermined.onAppear()
    XCTAssertEqual(undetermined.state, .intro)

    let granted = makeSUT(FakePermission(.granted))
    granted.onAppear()
    XCTAssertEqual(granted.state, .ready)

    let denied = makeSUT(FakePermission(.denied))
    denied.onAppear()
    XCTAssertEqual(denied.state, .denied)
  }

  func test_allow_granted_becomesReady() async {
    let sut = makeSUT(FakePermission(.undetermined, answer: true))
    sut.onAppear()
    await sut.allow()
    XCTAssertEqual(sut.state, .ready)
  }

  func test_allow_refused_becomesDenied_thenRetryAfterSettings_isReady() async {
    let permission = FakePermission(.undetermined, answer: false)
    let sut = makeSUT(permission)
    sut.onAppear()
    await sut.allow()
    XCTAssertEqual(sut.state, .denied)

    permission.set(.granted)  // người học bật lại trong Cài đặt
    sut.retry()
    XCTAssertEqual(sut.state, .ready)
  }

  func test_micBusy_showsBusy() {
    let sut = makeSUT(FakePermission(.granted))
    sut.onAppear()
    recorder.startError = NSError(domain: "busy", code: 1)
    sut.startRecording()
    XCTAssertEqual(sut.state, .busy)
    XCTAssertFalse(sut.hasRecording)
  }

  // Slice 14: ghi, tự dừng, cắt ngang
  func test_autoStop15s() {
    let sut = makeSUT(FakePermission(.granted))
    sut.onAppear()
    sut.startRecording()
    XCTAssertEqual(sut.state, .recording(seconds: 0))

    ticker.fire(14)
    XCTAssertEqual(sut.state, .recording(seconds: 14))

    ticker.fire()
    XCTAssertEqual(sut.state, .stopped(autoStopped: true))
    XCTAssertEqual(recorder.stopCount, 1)
    XCTAssertFalse(ticker.isRunning)
    XCTAssertTrue(sut.hasRecording)
    XCTAssertTrue(recordedFileExists())
  }

  func test_stopEarly_isNotAutoStopped() {
    let sut = makeSUT(FakePermission(.granted))
    sut.onAppear()
    sut.startRecording()
    ticker.fire(3)
    sut.stopRecording()
    XCTAssertEqual(sut.state, .stopped(autoStopped: false))
    XCTAssertTrue(sut.hasRecording)
  }

  func test_interruption_discardsPartialRecording() {
    let sut = makeSUT(FakePermission(.granted))
    sut.onAppear()
    sut.startRecording()
    ticker.fire(6)

    recorder.onInterrupted?()

    XCTAssertEqual(sut.state, .interrupted)
    XCTAssertFalse(sut.hasRecording)
    XCTAssertFalse(recordedFileExists())
    XCTAssertFalse(ticker.isRunning)
  }

  // Slice 15: nghe lại, xóa, rời màn hình
  func test_play_usesRecordedFile() {
    let sut = makeSUT(FakePermission(.granted))
    sut.onAppear()
    sut.startRecording()
    sut.stopRecording()
    sut.play()
    XCTAssertEqual(player.playedURL, recorder.startedURL)
    XCTAssertTrue(sut.isPlaying)
    player.onFinished?()
    XCTAssertFalse(sut.isPlaying)
  }

  func test_delete_removesFile() {
    let sut = makeSUT(FakePermission(.granted))
    sut.onAppear()
    sut.startRecording()
    sut.stopRecording()
    XCTAssertTrue(recordedFileExists())

    sut.delete()

    XCTAssertFalse(recordedFileExists())
    XCTAssertFalse(sut.hasRecording)
    XCTAssertEqual(sut.notice, .deleted)
    XCTAssertEqual(sut.state, .ready)
  }

  func test_leave_stopsAndDeletes() {
    let sut = makeSUT(FakePermission(.granted))
    sut.onAppear()
    sut.startRecording()
    ticker.fire(4)

    sut.leave()

    XCTAssertEqual(recorder.stopCount, 1)
    XCTAssertFalse(ticker.isRunning)
    XCTAssertFalse(recordedFileExists())
    XCTAssertFalse(sut.hasRecording)
  }

  func test_recordingsStayInGivenLocalDirectory() {
    let sut = makeSUT(FakePermission(.granted))
    sut.onAppear()
    sut.startRecording()
    let url = try? XCTUnwrap(recorder.startedURL)
    XCTAssertEqual(
      url?.deletingLastPathComponent().standardizedFileURL, directory.standardizedFileURL)
    XCTAssertTrue(url?.isFileURL ?? false)
  }
}
