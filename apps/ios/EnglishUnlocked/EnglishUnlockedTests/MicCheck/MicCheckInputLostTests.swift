import XCTest

@testable import EnglishUnlocked

/// S2 (/verify EUALC-123): tháo tai nghe không được báo là "có cuộc gọi".
@MainActor
final class MicCheckInputLostTests: XCTestCase {
  func test_inputLost_hasOwnState_andDiscardsRecording() throws {
    let directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
    try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
    defer { try? FileManager.default.removeItem(at: directory) }
    let recorder = FakeRecorder()
    let ticker = ManualTicker()
    let sut = MicCheckViewModel(
      permission: FakePermission(.granted), recorder: recorder, player: FakePlayer(),
      ticker: ticker,
      directory: directory)
    sut.onAppear()
    sut.startRecording()
    ticker.fire(5)

    recorder.onInputLost?()

    XCTAssertEqual(sut.state, .inputLost)
    XCTAssertFalse(sut.hasRecording)
    XCTAssertFalse(
      recorder.startedURL.map { FileManager.default.fileExists(atPath: $0.path) } ?? true)
    XCTAssertEqual(recorder.stopCount, 1)
    XCTAssertFalse(ticker.isRunning)
  }

  func test_catalog_hasSeparateMessages() throws {
    let url = URL(fileURLWithPath: #filePath)
      .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
      .appendingPathComponent("App/Localizable.xcstrings")
    let json = try XCTUnwrap(
      JSONSerialization.jsonObject(with: Data(contentsOf: url)) as? [String: Any])
    let strings = try XCTUnwrap(json["strings"] as? [String: [String: Any]])
    func value(_ key: String, _ language: String) -> String? {
      let localizations = strings[key]?["localizations"] as? [String: [String: Any]]
      return (localizations?[language]?["stringUnit"] as? [String: Any])?["value"] as? String
    }
    let interrupted = try XCTUnwrap(value("micCheck.interrupted", "vi"))
    let inputLost = try XCTUnwrap(value("micCheck.inputLost", "vi"), "thiếu micCheck.inputLost")
    XCTAssertFalse(inputLost.contains("cuộc gọi"))
    // Cả hai câu nói rõ phần vừa ghi không còn.
    XCTAssertTrue(interrupted.contains("chưa được lưu"))
    XCTAssertTrue(inputLost.contains("chưa được lưu"))
  }
}
