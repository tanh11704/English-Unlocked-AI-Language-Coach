import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { NextIntlClientProvider } from "next-intl";
import { afterEach, expect, it, vi } from "vitest";
import { LearnerProfilePersonalityId } from "@/api/generated/model";
import content from "@/content/personalityPreview.json";
import { json, mockFetch } from "@/test/fetchMock";
import messages from "../../../../messages/vi.json";
import { LearnerSettings } from "./LearnerSettings";

afterEach(() => vi.unstubAllGlobals());

it("previews the same correction across all 32 choices without saving or calling AI", async () => {
  const user = userEvent.setup();
  const fetch = mockFetch(json(200, {
    goals: ["CONVERSATION"], dailyMinutes: 30, sourceLanguage: "vi", targetLanguage: "en", locale: "en-US",
  }));
  render(
    <NextIntlClientProvider locale="vi" messages={messages}>
      <LearnerSettings />
    </NextIntlClientProvider>,
  );
  await user.click(screen.getByRole("button", { name: messages.learner.title }));
  const style = await screen.findByLabelText(messages.learner.personality);
  const level = screen.getByLabelText(messages.learner.roast);
  expect(screen.getByRole("heading", { level: 2, name: messages.learner.preview })).toBeVisible();
  const jokes = ["", content.vi.joke1, content.vi.joke2, content.vi.joke3];
  const seriousReplies = new Set<string>();
  for (const id of Object.values(LearnerProfilePersonalityId)) {
    await user.selectOptions(style, id);
    const alwaysSerious = id === "HR_RECRUITER" || id === "IELTS_EXAMINER";
    const replies = new Set<string>();
    for (const value of ["0", "1", "2", "3"]) {
      await user.selectOptions(level, value);
      expect(screen.getByText("Yesterday I go to work.")).toBeVisible();
      const preview = screen.getByRole("status");
      expect(preview).toBeVisible();
      expect(preview).toHaveTextContent("Yesterday I went to work.");
      const reply = preview.textContent.trim();
      const joke = alwaysSerious ? "" : jokes[Number(value)];
      expect(reply, `${id} ${value}`).toBe(`${content.correction}${content.vi[id]}${joke && ` ${joke}`}`);
      replies.add(reply);
      if (value === "0") seriousReplies.add(reply);
    }
    expect(replies.size, id).toBe(alwaysSerious ? 1 : 4);
  }
  expect(seriousReplies.size).toBe(8);
  expect(fetch).toHaveBeenCalledTimes(1);
}, 15000);
