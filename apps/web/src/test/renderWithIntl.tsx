import { render } from "@testing-library/react";
import { NextIntlClientProvider } from "next-intl";
import type { ReactElement } from "react";
import vi from "../../messages/vi.json";

export function renderWithIntl(ui: ReactElement, messages: Record<string, unknown> = vi) {
  return render(
    <NextIntlClientProvider locale="vi" messages={messages}>
      {ui}
    </NextIntlClientProvider>,
  );
}
