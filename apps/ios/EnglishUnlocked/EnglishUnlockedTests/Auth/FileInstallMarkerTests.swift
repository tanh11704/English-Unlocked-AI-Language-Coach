import XCTest

@testable import EnglishUnlocked

/// P1 (/verify EUALC-123 lần 5): mở app trước lần mở khóa đầu, UserDefaults có thể giữ bản rỗng đã đọc lúc đó.
/// Mở khóa xong app tưởng là lần cài mới và xóa token hợp lệ. Dấu cài đặt phải là file đọc được cả khi máy khóa.
final class FileInstallMarkerTests: XCTestCase {
  private var root: URL!
  private var url: URL!

  override func setUp() {
    root = FileManager.default.temporaryDirectory.appending(path: "marker-\(UUID().uuidString)")
    url = root.appending(path: "nested/auth.didLaunchBefore")
  }

  override func tearDown() {
    try? FileManager.default.removeItem(at: root)
  }

  func test_notSet_whenFileMissing() {
    XCTAssertFalse(FileInstallMarker(url: url).isSet)
  }

  /// Không có bộ nhớ đệm: lần mở sau (instance mới) đọc thẳng từ đĩa.
  func test_set_createsFileInMissingDirectory_andNextLaunchSeesIt() throws {
    try FileInstallMarker(url: url).set()

    XCTAssertTrue(FileManager.default.fileExists(atPath: url.path(percentEncoded: false)))
    XCTAssertTrue(FileInstallMarker(url: url).isSet)
  }

  /// FileProtectionType.none: đọc được trước lần mở khóa đầu tiên. Simulator không hỗ trợ data protection (đọc lại
  /// `protectionKey` luôn ra nil), nên kiểm tùy chọn ghi qua hàm inject; thuộc tính thật trên đĩa chỉ kiểm trên máy.
  func test_set_writesFileWithoutDataProtection() throws {
    let recorded = RecordedWriteOptions()
    let marker = FileInstallMarker(url: url) { data, url, options in
      recorded.value = options
      try data.write(to: url, options: options)
    }

    try marker.set()

    XCTAssertTrue(try XCTUnwrap(recorded.value).contains(.noFileProtection))
    #if !targetEnvironment(simulator)
      let attributes = try FileManager.default.attributesOfItem(
        atPath: url.path(percentEncoded: false))
      XCTAssertEqual(attributes[.protectionKey] as? FileProtectionType, FileProtectionType.none)
    #endif
  }

  func test_set_twice_doesNotThrow() throws {
    try FileInstallMarker(url: url).set()
    XCTAssertNoThrow(try FileInstallMarker(url: url).set())
  }

  /// Lần mở sau vẫn giữ token của lần cài này, không xóa lại.
  func test_guardedStore_withFileMarker_keepsTokenOfThisInstallOnNextLaunch() throws {
    let keychain = InMemoryTokenStore(AuthTokens(accessToken: "old-a", refreshToken: "old-r"))
    let fresh = AuthTokens(accessToken: "a", refreshToken: "r")
    let firstLaunch = FreshInstallGuardedTokenStore(
      marker: FileInstallMarker(url: url), store: keychain, isProtectedDataAvailable: { true })
    XCTAssertNil(try firstLaunch.load())
    try firstLaunch.save(fresh)

    let nextLaunch = FreshInstallGuardedTokenStore(
      marker: FileInstallMarker(url: url), store: keychain, isProtectedDataAvailable: { true })

    XCTAssertEqual(try nextLaunch.load(), fresh)
  }

  /// S1 (/verify EUALC-123 lần 6): đổi tên hoặc vị trí file dấu thì lần mở sau của mọi người dùng bị coi là
  /// lần cài mới và token bị xóa. Viết thẳng chuỗi, không dùng hằng số của code, để đổi tên trong code là test đỏ.
  func test_standardMarker_fileNameIsFrozen() {
    XCTAssertEqual(FileInstallMarker.standard.url.lastPathComponent, "auth.didLaunchBefore")
    XCTAssertEqual(
      FileInstallMarker.standard.url.deletingLastPathComponent(), URL.applicationSupportDirectory)
  }

  func test_appEnvironment_usesFileMarkerInApplicationSupport() throws {
    let marker = try XCTUnwrap(AppEnvironment.installMarker as? FileInstallMarker)
    XCTAssertEqual(marker.url, FileInstallMarker.standard.url)
    XCTAssertEqual(marker.url.deletingLastPathComponent(), URL.applicationSupportDirectory)
  }
}

private final class RecordedWriteOptions: @unchecked Sendable {
  private let lock = NSLock()
  private var _value: Data.WritingOptions?
  var value: Data.WritingOptions? {
    get { lock.withLock { _value } }
    set { lock.withLock { _value = newValue } }
  }
}
