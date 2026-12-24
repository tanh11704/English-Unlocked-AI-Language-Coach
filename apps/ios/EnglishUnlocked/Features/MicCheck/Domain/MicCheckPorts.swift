import Foundation

enum MicPermission: Equatable, Sendable {
  case undetermined, granted, denied
}

protocol MicPermissionProviding: Sendable {
  var current: MicPermission { get }
  func request() async -> Bool
}

/// Ghi âm vào file cục bộ. Không upload, không log nội dung.
@MainActor
protocol AudioRecording: AnyObject {
  /// Hệ thống cần dùng âm thanh cho việc khác: cuộc gọi, Siri, báo thức.
  var onInterrupted: (() -> Void)? { get set }
  /// Micro hoặc tai nghe đang dùng để ghi bị ngắt.
  var onInputLost: (() -> Void)? { get set }
  func start(to url: URL) throws
  func stop()
}

@MainActor
protocol AudioPlaying: AnyObject {
  var onFinished: (() -> Void)? { get set }
  /// Hệ thống dừng phát giữa chừng: cuộc gọi, Siri, báo thức hoặc mất thiết bị phát.
  var onInterrupted: (() -> Void)? { get set }
  func play(_ url: URL) throws
  func stop()
}

/// Gọi `tick` mỗi giây khi đang ghi.
@MainActor
protocol SecondTicker: AnyObject {
  func start(_ tick: @escaping @MainActor () -> Void)
  func stop()
}
