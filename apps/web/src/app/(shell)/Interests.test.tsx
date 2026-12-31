import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { NextIntlClientProvider } from "next-intl";
import { afterEach, expect, it, vi } from "vitest";
import { json, mockFetch, problem } from "@/test/fetchMock";
import en from "../../../messages/en.json";
import { FlexSuggestions } from "./Interests";

afterEach(() => vi.unstubAllGlobals());

function renderSuggestions() {
  render(
    <NextIntlClientProvider locale="en" messages={en}>
      <QueryClientProvider client={new QueryClient()}>
        <FlexSuggestions />
      </QueryClientProvider>
    </NextIntlClientProvider>,
  );
}

it("guides learners without saved topics back to Profile", async () => {
  mockFetch(new Response(null, { status: 204 }));
  renderSuggestions();
  expect(await screen.findByText(en.interests.empty)).toBeVisible();
});

it("retries Flex Talk suggestions and preserves the learner's wording across locales", async () => {
  const user = userEvent.setup();
  mockFetch(problem(502, "INTERNAL_ERROR"), json(200, { tags: ["music"], customText: "Nuôi mèo" }));
  renderSuggestions();
  expect(screen.getByRole("status")).toHaveTextContent(en.interests.loading);
  expect(await screen.findByRole("alert")).toHaveTextContent(en.interests.loadError);
  await user.click(screen.getByRole("button", { name: en.learner.retry }));
  expect(await screen.findByText("Nuôi mèo")).toBeVisible();
  expect(screen.getByText(en.interests.music)).toBeVisible();
});
