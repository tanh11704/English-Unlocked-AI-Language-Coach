import Foundation

/// Dấu cài đặt là một file trong Application Support, mất khi gỡ app.
///
/// Không dùng UserDefaults: mở app trước lần mở khóa đầu (sau khi khởi động lại máy), UserDefaults có thể giữ bản
/// rỗng đã đọc lúc đó, mở khóa xong app tưởng là lần cài mới và xóa token hợp lệ. `isSet` chỉ hỏi file có tồn tại
/// không (`stat`, đọc metadata), không lưu đệm. Metadata đọc được cả trước lần mở khóa đầu, bất kể protection
/// class; đây là điều sửa lỗi. `.noFileProtection` chỉ là phòng hờ nếu sau này cần đọc nội dung file.
struct FileInstallMarker: InstallMarker {
  /// Tên file dấu. Đổi tên hoặc vị trí thì mọi người dùng bị coi là cài mới và mất token ở lần mở sau.
  static let fileName = "auth.didLaunchBefore"
  static let standard = FileInstallMarker(
    url: URL.applicationSupportDirectory.appending(path: fileName, directoryHint: .notDirectory))

  typealias Write = @Sendable (Data, URL, Data.WritingOptions) throws -> Void

  let url: URL
  /// Inject cho test: simulator không hỗ trợ data protection nên không đọc lại được thuộc tính bảo vệ của file.
  private let write: Write

  init(
    url: URL,
    write: @escaping Write = { data, url, options in try data.write(to: url, options: options) }
  ) {
    self.url = url
    self.write = write
  }

  var isSet: Bool { FileManager.default.fileExists(atPath: url.path(percentEncoded: false)) }

  func set() throws {
    try FileManager.default.createDirectory(
      at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
    try write(Data(), url, [.atomic, .noFileProtection])
  }
}
