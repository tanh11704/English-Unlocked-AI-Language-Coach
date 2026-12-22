// Backend giả cho E2E, trả lời đúng contract api/API_SPEC.yaml cho login và me. Không dùng dependency.
import { createServer } from "node:http";

const PORT = Number(process.env.STUB_PORT ?? 18765);
export const E2E_USER = { email: "an@example.com", password: "mat-khau-dung" };
const ACCESS = "e2e-access-token";

const problem = (res, status, errorCode) => {
  res.writeHead(status, { "content-type": "application/problem+json" });
  res.end(JSON.stringify({ type: "about:blank", title: errorCode, status, errorCode }));
};

const json = (res, status, body) => {
  res.writeHead(status, { "content-type": "application/json" });
  res.end(JSON.stringify(body));
};

createServer(async (req, res) => {
  if (req.method === "GET" && req.url === "/health") return json(res, 200, { ok: true });

  if (req.method === "POST" && req.url === "/api/v1/auth/login") {
    let raw = "";
    for await (const chunk of req) raw += chunk;
    const { email, password } = JSON.parse(raw || "{}");
    if (email === E2E_USER.email && password === E2E_USER.password) {
      return json(res, 200, { accessToken: ACCESS, refreshToken: "e2e-refresh-token", tokenType: "Bearer", expiresIn: 900 });
    }
    return problem(res, 401, "IDENTITY_INVALID_CREDENTIALS");
  }

  if (req.method === "GET" && req.url === "/api/v1/me") {
    if (req.headers.authorization !== `Bearer ${ACCESS}`) return problem(res, 401, "UNAUTHENTICATED");
    return json(res, 200, { id: "0190f0c0-0000-7000-8000-000000000001", email: E2E_USER.email, displayName: "An", createdAt: "2026-12-22T00:00:00Z" });
  }

  problem(res, 404, "INVALID_REQUEST");
}).listen(PORT, "127.0.0.1", () => console.log(`stub backend :${PORT}`));
