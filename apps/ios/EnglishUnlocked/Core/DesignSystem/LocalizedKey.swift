import SwiftUI

/// Key của String Catalog, dùng được cho cả `Text` và thông báo VoiceOver.
struct LocalizedKey: Equatable {
  let key: String
  init(_ key: String) { self.key = key }

  var text: String { String(localized: String.LocalizationValue(key)) }
}

extension Text {
  init(_ key: LocalizedKey) {
    self.init(LocalizedStringKey(key.key))
  }
}
