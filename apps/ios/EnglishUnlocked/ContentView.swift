import OpenAPIRuntime
import OpenAPIURLSession
import SwiftUI

struct ContentView: View {
    @State private var statusText = "Đang kiểm tra API..."

    var body: some View {
        VStack(spacing: 16) {
            Text("English Unlocked")
                .font(.title2.bold())
            Text(statusText)
                .font(.footnote)
                .multilineTextAlignment(.center)
        }
        .padding()
        .task {
            await testGetUser()
        }
    }

    private func testGetUser() async {
        guard let serverURL = URL(string: "http://localhost:8080") else { return }
        let client = Client(
            serverURL: serverURL,
            transport: URLSessionTransport()
        )
        let missingId = UUID().uuidString
        do {
            let response = try await client.getUser(path: .init(id: missingId))
            switch response {
            case .ok(let okResponse):
                let user = try okResponse.body.json
                statusText = "User: \(user.displayName)"
                print("User:", user)
            case .notFound(let notFound):
                let problem = try notFound.body.application_problem_plus_json
                statusText = "404 errorCode: \(problem.errorCode ?? "unknown")"
                print("404 Problem:", problem)
            case .undocumented(let statusCode, _):
                statusText = "Unexpected status: \(statusCode)"
                print("Undocumented status:", statusCode)
            }
        } catch {
            statusText = "Error: \(error.localizedDescription)"
            print("Request error:", error)
        }
    }
}
