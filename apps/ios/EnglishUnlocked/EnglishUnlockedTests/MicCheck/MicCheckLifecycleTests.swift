import XCTest

@testable import EnglishUnlocked

/// S5 (/verify EUALC-123): bản ghi không được nằm lại trên máy ngoài màn Thử micro.
@MainActor
final class MicCheckLifecycleTests: XCTestCase {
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

  private func makeSUT(_ permission: MicPermissionProviding) -> MicCheckViewModel {
    MicCheckViewModel(
      permission: permission, recorder: recorder, player: player, ticker: ticker,
      directory: directory)
  }

  private func exists(_ url: URL?) -> Bool {
    url.map { FileManager.default.fileExists(atPath: $0.path) } ?? false
  }

  func test_onAppear_removesLeftoverRecordingsOnly() throws {
    let leftover = directory.appendingPathComponent("mic-check-crashed.m4a")
    let unrelated = directory.appendingPathComponent("other.txt")
    FileManager.default.createFile(atPath: leftover.path, contents: Data([1]))
    FileManager.default.createFile(atPath: unrelated.path, contents: Data([1]))

    makeSUT(FakePermission(.granted)).onAppear()

    XCTAssertFalse(exists(leftover))
    XCTAssertTrue(exists(unrelated))
  }

  func test_leave_afterRecordingFinished_deletesFile() {
    let sut = makeSUT(FakePermission(.granted))
    sut.onAppear()
    sut.startRecording()
    sut.stopRecording()

    sut.leave()

    XCTAssertFalse(exists(recorder.startedURL))
    XCTAssertFalse(sut.hasRecording)
  }

  func test_leave_whilePlaying_stopsPlaybackAndDeletes() {
    let sut = makeSUT(FakePermission(.granted))
    sut.onAppear()
    sut.startRecording()
    sut.stopRecording()
    sut.play()

    sut.leave()

    XCTAssertEqual(player.stopCount, 1)
    XCTAssertFalse(sut.isPlaying)
    XCTAssertFalse(exists(recorder.startedURL))
  }

  func test_permissionAnsweredAfterLeaving_doesNotOverrideState() async {
    let permission = PendingPermission()
    let sut = makeSUT(permission)
    sut.onAppear()
    let allow = Task { await sut.allow() }
    while !permission.asked { await Task.yield() }
    XCTAssertEqual(sut.state, .requesting)

    sut.leave()
    let afterLeave = sut.state
    permission.answer(true)
    await allow.value

    XCTAssertEqual(sut.state, afterLeave)
  }
}
