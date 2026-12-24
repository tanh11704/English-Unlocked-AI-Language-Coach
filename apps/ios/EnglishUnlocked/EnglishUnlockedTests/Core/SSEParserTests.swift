import XCTest

@testable import EnglishUnlocked

struct ByteSequence: AsyncSequence, Sendable {
  typealias Element = UInt8
  let bytes: [UInt8]
  init(_ text: String) { bytes = Array(text.utf8) }

  struct AsyncIterator: AsyncIteratorProtocol {
    var index = 0
    let bytes: [UInt8]
    mutating func next() async -> UInt8? {
      guard index < bytes.count else { return nil }
      defer { index += 1 }
      return bytes[index]
    }
  }

  func makeAsyncIterator() -> AsyncIterator { AsyncIterator(bytes: bytes) }
}

final class SSEParserTests: XCTestCase {
  private func parse(_ text: String) async throws -> [ServerSentEvent] {
    var result: [ServerSentEvent] = []
    for try await event in SSEParser.events(ByteSequence(text)) { result.append(event) }
    return result
  }

  func test_dataOnlyEvent() async throws {
    let events = try await parse("data: xin chào\n\n")
    XCTAssertEqual(events, [ServerSentEvent(event: nil, data: "xin chào", id: nil)])
  }

  func test_multilineData_eventAndId() async throws {
    let events = try await parse("event: delta\nid: 7\ndata: Hello\ndata: world\n\n")
    XCTAssertEqual(events, [ServerSentEvent(event: "delta", data: "Hello\nworld", id: "7")])
  }

  func test_ignoresComments_handlesCRLF_andNoSpaceAfterColon() async throws {
    let events = try await parse(": keep-alive\r\ndata:a\r\n\r\ndata: b\r\rdata: c\n\n")
    XCTAssertEqual(events.map(\.data), ["a", "b", "c"])
  }

  func test_blankLineWithoutData_dispatchesNothing() async throws {
    let events = try await parse("event: ping\n\n")
    XCTAssertEqual(events, [])
  }

  func test_unterminatedLastEvent_isDropped() async throws {
    let events = try await parse("data: one\n\ndata: half")
    XCTAssertEqual(events.map(\.data), ["one"])
  }

  func test_client_readsStreamViaURLSessionBytes() async throws {
    let session = StubURLProtocol.makeSession(
      .init(
        status: 200, headers: ["Content-Type": "text/event-stream"],
        body: Data("data: 1\n\ndata: 2\n\n".utf8)))
    var data: [String] = []
    for try await event in SSEClient.events(
      for: URLRequest(url: URL(string: "https://api.test.invalid/sse")!), session: session)
    {
      data.append(event.data)
    }
    XCTAssertEqual(data, ["1", "2"])
  }

  func test_client_non2xx_throws() async {
    let session = StubURLProtocol.makeSession(.init(status: 401, body: Data()))
    do {
      for try await _ in SSEClient.events(
        for: URLRequest(url: URL(string: "https://api.test.invalid/sse")!), session: session)
      {}
      XCTFail("phải ném lỗi")
    } catch {
      XCTAssertEqual(error as? SSEError, .badStatus(401))
    }
  }
}
