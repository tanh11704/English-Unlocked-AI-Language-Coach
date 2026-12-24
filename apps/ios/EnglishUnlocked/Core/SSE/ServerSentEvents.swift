import Foundation

struct ServerSentEvent: Equatable, Sendable {
  var event: String?
  var data: String
  var id: String?
}

enum SSEError: Error, Equatable {
  case badStatus(Int)
}

enum SSEParser {
  /// Tách luồng byte `text/event-stream` thành event (WHATWG HTML §9.2).
  /// Event cuối chưa có dòng trống kết thúc thì bỏ, đúng như spec.
  static func events<S: AsyncSequence & Sendable>(_ bytes: S) -> AsyncThrowingStream<
    ServerSentEvent, Error
  >
  where S.Element == UInt8 {
    AsyncThrowingStream { continuation in
      let task = Task {
        var state = State()
        var line: [UInt8] = []
        var previousWasCR = false
        do {
          for try await byte in bytes {
            switch byte {
            case 0x0A where previousWasCR:
              previousWasCR = false
            case 0x0A, 0x0D:
              previousWasCR = byte == 0x0D
              if let event = state.consume(line) { continuation.yield(event) }
              line.removeAll(keepingCapacity: true)
            default:
              previousWasCR = false
              line.append(byte)
            }
          }
          continuation.finish()
        } catch {
          continuation.finish(throwing: error)
        }
      }
      continuation.onTermination = { _ in task.cancel() }
    }
  }

  private struct State {
    var event: String?
    var data: [String] = []
    var id: String?

    /// Trả event khi gặp dòng trống.
    mutating func consume(_ bytes: [UInt8]) -> ServerSentEvent? {
      guard !bytes.isEmpty else { return dispatch() }
      let line = String(decoding: bytes, as: UTF8.self)
      if line.hasPrefix(":") { return nil }
      let field: Substring
      var value: Substring
      if let colon = line.firstIndex(of: ":") {
        field = line[..<colon]
        value = line[line.index(after: colon)...]
        if value.hasPrefix(" ") { value = value.dropFirst() }
      } else {
        field = Substring(line)
        value = ""
      }
      switch field {
      case "data": data.append(String(value))
      case "event": event = String(value)
      case "id": id = String(value)
      default: break
      }
      return nil
    }

    private mutating func dispatch() -> ServerSentEvent? {
      defer {
        event = nil
        data = []
      }
      guard !data.isEmpty else { return nil }
      return ServerSentEvent(event: event, data: data.joined(separator: "\n"), id: id)
    }
  }
}

enum SSEClient {
  /// Mở luồng SSE bằng `URLSession.bytes`. Request mang sẵn header xác thực nếu cần.
  static func events(for request: URLRequest, session: URLSession = .shared) -> AsyncThrowingStream<
    ServerSentEvent, Error
  > {
    var streamRequest = request
    streamRequest.setValue("text/event-stream", forHTTPHeaderField: "Accept")
    let request = streamRequest
    return AsyncThrowingStream { continuation in
      let task = Task {
        do {
          let (bytes, response) = try await session.bytes(for: request)
          let status = (response as? HTTPURLResponse)?.statusCode ?? 0
          guard (200..<300).contains(status) else { throw SSEError.badStatus(status) }
          for try await event in SSEParser.events(bytes) { continuation.yield(event) }
          continuation.finish()
        } catch {
          continuation.finish(throwing: error)
        }
      }
      continuation.onTermination = { _ in task.cancel() }
    }
  }
}
