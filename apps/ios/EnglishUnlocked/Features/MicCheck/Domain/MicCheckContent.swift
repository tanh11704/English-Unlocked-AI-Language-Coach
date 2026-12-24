import UIKit

/// Nội dung học tiếng Anh của màn Thử micro. Giữ nguyên ở mọi ngôn ngữ giao diện, không đặt trong String Catalog.
enum MicCheckContent {
  /// Dấu "…" là chỗ người học đọc tên mình (xem `micCheck.blankHint`).
  static let samplePrompt = "Hello, my name is …"
  /// VoiceOver chỉ đọc phần câu, không đọc dấu "…".
  static let samplePromptSpoken = "Hello, my name is"
  /// App theo tiếng Anh Mỹ (quyết định của người dùng, /verify EUALC-123 lần 2).
  static let speechLanguage = "en-US"

  static var samplePromptAccessibilityLabel: NSAttributedString {
    NSAttributedString(
      string: samplePromptSpoken, attributes: [.accessibilitySpeechLanguage: speechLanguage])
  }
}
