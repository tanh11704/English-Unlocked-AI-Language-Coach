import AVFoundation
import XCTest

@testable import EnglishUnlocked

/// S4 (/verify EUALC-123 lần 3): đọc notification của AVAudioSession và nối vào player.
/// S3: nghe lại qua tai nghe đang đeo; rút hoặc mất kết nối thì dừng, không chuyển ra loa ngoài.
@MainActor
final class SystemAudioNotificationTests: XCTestCase {
  private let session = AVAudioSession.sharedInstance()

  private func interruption(_ type: AVAudioSession.InterruptionType?) -> Notification {
    Notification(
      name: AVAudioSession.interruptionNotification, object: session,
      userInfo: type.map { [AVAudioSessionInterruptionTypeKey: $0.rawValue] })
  }

  private func routeChange(_ reason: AVAudioSession.RouteChangeReason) -> Notification {
    Notification(
      name: AVAudioSession.routeChangeNotification, object: session,
      userInfo: [AVAudioSessionRouteChangeReasonKey: reason.rawValue])
  }

  func test_interruptionBegan_onlyForBeganType() {
    XCTAssertTrue(AudioRouteChange.isInterruptionBegan(interruption(.began)))
    XCTAssertFalse(AudioRouteChange.isInterruptionBegan(interruption(.ended)))
    XCTAssertFalse(AudioRouteChange.isInterruptionBegan(interruption(nil)))
  }

  func test_oldDeviceUnavailable_onlyForThatReason() {
    XCTAssertTrue(AudioRouteChange.isOldDeviceUnavailable(routeChange(.oldDeviceUnavailable)))
    XCTAssertFalse(AudioRouteChange.isOldDeviceUnavailable(routeChange(.newDeviceAvailable)))
    XCTAssertFalse(AudioRouteChange.isOldDeviceUnavailable(routeChange(.categoryChange)))
  }

  func test_lostInput_ignoresOtherReasons_andMissingPreviousRoute() {
    XCTAssertFalse(AudioRouteChange.lostInput(routeChange(.newDeviceAvailable)))
    // Không có thông tin route trước thì không kết luận là mất micro.
    XCTAssertFalse(AudioRouteChange.lostInput(routeChange(.oldDeviceUnavailable)))
  }

  private final class Calls {
    var interruptions = 0
    var routeLost = 0
  }

  /// Cấu hình giống `SystemAudioPlayer`: cả ngắt lẫn mất thiết bị phát đều dừng phát.
  private func playerMonitor(_ center: NotificationCenter) -> (AudioSessionMonitor, Calls) {
    let calls = Calls()
    let monitor = AudioSessionMonitor(
      center: center, session: session, routeLost: AudioRouteChange.isOldDeviceUnavailable,
      onInterruption: { calls.interruptions += 1 }, onRouteLost: { calls.routeLost += 1 })
    return (monitor, calls)
  }

  func test_monitor_reportsOnlyInterruptionBegan() {
    let center = NotificationCenter()
    let (monitor, calls) = playerMonitor(center)

    center.post(interruption(.ended))
    XCTAssertEqual(calls.interruptions, 0)
    center.post(interruption(.began))

    XCTAssertEqual(calls.interruptions, 1)
    withExtendedLifetime(monitor) {}
  }

  func test_monitor_headphonesRemoved_reportsRouteLost() {
    let center = NotificationCenter()
    let (monitor, calls) = playerMonitor(center)

    center.post(routeChange(.newDeviceAvailable))
    XCTAssertEqual(calls.routeLost, 0)
    center.post(routeChange(.oldDeviceUnavailable))

    XCTAssertEqual(calls.routeLost, 1)
    withExtendedLifetime(monitor) {}
  }

  func test_monitor_stopsObservingWhenReleased() {
    let center = NotificationCenter()
    var (monitor, calls): (AudioSessionMonitor?, Calls) = playerMonitor(center)
    XCTAssertNotNil(monitor)
    monitor = nil

    center.post(interruption(.began))

    XCTAssertEqual(calls.interruptions, 0)
  }

  func test_player_routesToBluetoothHeadphones_whenWorn() {
    let options = SystemAudioPlayer.categoryOptions
    XCTAssertTrue(options.contains(.allowBluetoothA2DP), "AirPods/tai nghe Bluetooth")
    // Không đeo tai nghe thì ra loa ngoài, không ra loa thoại.
    XCTAssertTrue(options.contains(.defaultToSpeaker))
  }
}
