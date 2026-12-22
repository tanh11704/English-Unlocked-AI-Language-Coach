import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { calledRequest, mockFetch, problem } from "@/test/fetchMock";
import { renderWithIntl } from "@/test/renderWithIntl";
import { LoginForm } from "./LoginForm";

const router = { replace: vi.fn(), refresh: vi.fn() };
const search = { params: new URLSearchParams() };
vi.mock("next/navigation", () => ({
  useRouter: () => router,
  useSearchParams: () => search.params,
}));

async function fillAndSubmit() {
  await userEvent.type(screen.getByLabelText("Email"), "an@example.com");
  await userEvent.type(screen.getByLabelText("Mật khẩu"), "mat-khau-dai");
  await userEvent.click(screen.getByRole("button", { name: "Đăng nhập" }));
}

describe("LoginForm", () => {
  beforeEach(() => {
    router.replace.mockReset();
    search.params = new URLSearchParams();
  });
  afterEach(() => vi.unstubAllGlobals());

  it("gửi tới /bff/auth/login rồi về trang đang mở trước đó", async () => {
    search.params = new URLSearchParams({ next: "/learn" });
    const fetchFn = mockFetch(new Response(null, { status: 204 }));
    renderWithIntl(<LoginForm />);

    await fillAndSubmit();

    const sent = calledRequest(fetchFn);
    expect(new URL(sent.url, "http://localhost").pathname).toBe("/bff/auth/login");
    expect(sent.method).toBe("POST");
    expect(await sent.json()).toEqual({ email: "an@example.com", password: "mat-khau-dai" });
    expect(router.replace).toHaveBeenCalledWith("/learn");
  });

  it.each([
    "https://evil.example",
    "//evil.example",
    "/\\evil.example",
    // Trình duyệt bỏ tab, LF, CR khi phân tích URL nên các dạng này thành //evil.example.
    "/\t/evil.example",
    "/\n/evil.example",
    "/\r/evil.example",
    "\t//evil.example",
  ])(
    "next=%s không phải đường dẫn nội bộ thì về trang chủ",
    async (next) => {
      search.params = new URLSearchParams({ next });
      mockFetch(new Response(null, { status: 204 }));
      renderWithIntl(<LoginForm />);

      await fillAndSubmit();

      expect(router.replace).toHaveBeenCalledWith("/");
    },
  );

  it("sai thông tin: báo nhẹ nhàng, giữ email đã nhập", async () => {
    mockFetch(problem(401, "IDENTITY_INVALID_CREDENTIALS"));
    renderWithIntl(<LoginForm />);

    await fillAndSubmit();

    expect(await screen.findByRole("alert")).toHaveTextContent("Email hoặc mật khẩu chưa đúng. Bạn kiểm tra lại nhé.");
    expect(screen.getByLabelText("Email")).toHaveValue("an@example.com");
    expect(router.replace).not.toHaveBeenCalled();
  });

  it("mất kết nối: báo thử lại sau", async () => {
    mockFetch(new TypeError("Failed to fetch"));
    renderWithIntl(<LoginForm />);

    await fillAndSubmit();

    expect(await screen.findByRole("alert")).toHaveTextContent("Không kết nối được. Bạn thử lại sau ít phút nhé.");
  });

  it.each([502, 503])("BFF trả %i: báo lỗi kết nối, giữ email đã nhập", async (status) => {
    mockFetch(problem(status, "INTERNAL_ERROR"));
    renderWithIntl(<LoginForm />);

    await fillAndSubmit();

    expect(await screen.findByRole("alert")).toHaveTextContent("Không kết nối được. Bạn thử lại sau ít phút nhé.");
    expect(screen.getByLabelText("Email")).toHaveValue("an@example.com");
  });

  it("BFF trả 500: vẫn là câu chung, không nhầm sang lỗi kết nối", async () => {
    mockFetch(problem(500, "INTERNAL_ERROR"));
    renderWithIntl(<LoginForm />);

    await fillAndSubmit();

    expect(await screen.findByRole("alert")).toHaveTextContent("Đã có trục trặc. Bạn thử lại sau ít phút nhé.");
  });

  it("giữ nguyên đường dẫn nội bộ kèm query và hash", async () => {
    search.params = new URLSearchParams({ next: "/learn/vocabulary?deck=1#card" });
    mockFetch(new Response(null, { status: 204 }));
    renderWithIntl(<LoginForm />);

    await fillAndSubmit();

    expect(router.replace).toHaveBeenCalledWith("/learn/vocabulary?deck=1#card");
  });

  it.each([403, 404])("BFF trả %i INVALID_REQUEST: không đổ cho người học là sai mật khẩu", async (status) => {
    mockFetch(problem(status, "INVALID_REQUEST"));
    renderWithIntl(<LoginForm />);

    await fillAndSubmit();

    expect(await screen.findByRole("alert")).toHaveTextContent("Đã có trục trặc. Bạn thử lại sau ít phút nhé.");
  });

  it("400 INVALID_REQUEST (email sai định dạng): báo kiểm tra lại email hoặc mật khẩu", async () => {
    mockFetch(problem(400, "INVALID_REQUEST"));
    renderWithIntl(<LoginForm />);

    await fillAndSubmit();

    expect(await screen.findByRole("alert")).toHaveTextContent("Email hoặc mật khẩu chưa đúng. Bạn kiểm tra lại nhé.");
  });

  it("ô nhập dùng token viền đạt tương phản, không dùng viền trang trí", () => {
    mockFetch();
    renderWithIntl(<LoginForm />);
    for (const label of ["Email", "Mật khẩu"]) {
      const input = screen.getByLabelText(label);
      expect(input.className, label).toMatch(/\bborder-input-border\b/);
      expect(input.className, label).not.toMatch(/\bborder-border\b/);
    }
  });
});
