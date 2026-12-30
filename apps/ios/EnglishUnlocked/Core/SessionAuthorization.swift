import Foundation
import HTTPTypes
import OpenAPIRuntime

struct SessionAuthorization: ClientMiddleware {
  let token: String

  func intercept(
    _ request: HTTPRequest, body: HTTPBody?, baseURL: URL, operationID: String,
    next: @concurrent @Sendable (HTTPRequest, HTTPBody?, URL) async throws -> (HTTPResponse, HTTPBody?)
  ) async throws -> (HTTPResponse, HTTPBody?) {
    var request = request
    request.headerFields[.authorization] = "Bearer \(token)"
    request.headerFields[.cacheControl] = "no-store"
    return try await next(request, body, baseURL)
  }
}
