import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { NextIntlClientProvider } from "next-intl";
import { afterEach, expect, it, vi } from "vitest";
import { json, mockFetch } from "@/test/fetchMock";
import viMessages from "../../../../messages/vi.json";
import { FlexSuggestions } from "../Interests";
import { CoachingSession } from "./CoachingSession";

afterEach(() => vi.unstubAllGlobals());

it("turns off jokes for this session in one tap without confirmation", async () => {
  const user = userEvent.setup();
  mockFetch(json(200, { tags: ["music"] }));
  render(
    <NextIntlClientProvider locale="vi" messages={viMessages}>
      <QueryClientProvider client={new QueryClient()}>
        <CoachingSession><FlexSuggestions /></CoachingSession>
      </QueryClientProvider>
    </NextIntlClientProvider>,
  );
  expect(await screen.findByText(viMessages.interests.music)).toBeVisible();
  await user.click(screen.getByRole("button", { name: "Nghiêm túc giúp tôi" }));
  expect(screen.getByRole("status")).toHaveTextContent("Đã tắt đùa trong phiên này.");
  expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
});
