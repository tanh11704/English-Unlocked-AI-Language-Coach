import SwiftUI
import UIKit

/// Nội dung học tiếng Anh: VoiceOver đọc bằng giọng Anh ở mọi ngôn ngữ giao diện.
enum EnglishSpeech {
  static let language = "en-US"

  static func label(_ spoken: String) -> NSAttributedString {
    NSAttributedString(string: spoken, attributes: [.accessibilitySpeechLanguage: language])
  }
}

/// Dùng trong `accessibilityRepresentation` của câu tiếng Anh.
struct EnglishSpeechLabel: UIViewRepresentable {
  let spoken: String

  func makeUIView(context: Context) -> UILabel {
    let label = UILabel()
    label.accessibilityLanguage = EnglishSpeech.language
    return label
  }

  func updateUIView(_ label: UILabel, context: Context) {
    label.text = spoken
    label.accessibilityAttributedLabel = EnglishSpeech.label(spoken)
  }
}
