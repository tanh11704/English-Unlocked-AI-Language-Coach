import Foundation
import Observation
import UIKit

@MainActor
@Observable
final class AppState {
  enum Phase: Equatable {
    case signedOut(LoginMessage?)
    case signedIn
    /// Chưa đọc được Keychain (máy vừa khởi động lại chưa mở khóa, hoặc chưa xóa được token của lần cài trước).
    /// Không xóa gì ở trạng thái này.
    case storageUnavailable
  }

  private(set) var phase: Phase {
    didSet {
      if phase != .storageUnavailable { storageRetryFailed = false }
    }
  }
  /// Xóa token khi đăng xuất thất bại: vẫn đang đăng nhập, người học chạm Đăng xuất để thử lại.
  private(set) var signOutFailed = false
  /// Tăng mỗi lần đăng xuất thất bại, kể cả lần liên tiếp, để VoiceOver đọc lại thông báo.
  private(set) var signOutFailureVersion = 0
  /// Người học chạm Thử lại mà Keychain vẫn chưa đọc được. Lần thử tự động lỗi thì không bật, để không làm hoảng.
  private(set) var storageRetryFailed = false
  /// Tăng mỗi lần chạm Thử lại vẫn lỗi, để VoiceOver đọc lại phản hồi.
  private(set) var storageRetryFailureVersion = 0
  private let store: TokenStore
  @ObservationIgnored private let notifications: NotificationCenter
  @ObservationIgnored private nonisolated(unsafe) var unlockObserver: NSObjectProtocol?

  init(store: TokenStore, notifications: NotificationCenter = .default) {
    self.store = store
    self.notifications = notifications
    phase = Self.phase(from: store)
    unlockObserver = notifications.addObserver(
      forName: UIApplication.protectedDataDidBecomeAvailableNotification, object: nil, queue: .main
    ) { [weak self] _ in
      MainActor.assumeIsolated { self?.retryStorage() }
    }
  }

  deinit {
    if let unlockObserver { notifications.removeObserver(unlockObserver) }
  }

  /// Ba trạng thái: có token, không có token, không đọc được Keychain. Đọc lỗi thì không xóa gì.
  private static func phase(from store: TokenStore) -> Phase {
    do {
      return try store.load() == nil ? .signedOut(nil) : .signedIn
    } catch {
      return .storageUnavailable
    }
  }

  /// Chạm Thử lại, máy được mở khóa hoặc app quay lại foreground.
  func retryStorage() {
    guard phase == .storageUnavailable else { return }
    phase = Self.phase(from: store)
  }

  /// Người học chạm Thử lại.
  func retryStorageByUser() {
    retryStorage()
    guard phase == .storageUnavailable else { return }
    storageRetryFailed = true
    storageRetryFailureVersion += 1
  }

  func signIn() {
    signOutFailed = false
    phase = .signedIn
  }

  /// Refresh bị từ chối. AuthSession đã xóa token.
  /// Đang ở màn đăng nhập (ví dụ request muộn sau khi đăng xuất) thì giữ nguyên màn hình.
  func sessionExpired() {
    guard phase == .signedIn else { return }
    phase = .signedOut(.sessionExpired)
  }

  /// Hiện chỉ xóa token trên máy. Thu hồi refresh token ở backend thuộc EUALC-137.
  /// Xóa thất bại thì không báo đã đăng xuất, vì lần mở sau app sẽ tự đăng nhập lại bằng token còn sót.
  func signOut() {
    do {
      try store.clear()
    } catch {
      signOutFailed = true
      signOutFailureVersion += 1
      return
    }
    signOutFailed = false
    phase = .signedOut(nil)
  }
}
