"use client";

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { ApiError } from "@/api/errors";
import { listenForLogout } from "@/api/logout";
import { type ReactNode, useEffect, useState } from "react";

export function QueryProvider({ children }: { children: ReactNode }) {
  const [client] = useState(() => new QueryClient({
    defaultOptions: {
      queries: {
        staleTime: 30_000,
        // Client đã thử khôi phục phiên khi gặp 401.
        retry: (count, error) => count < 1 && !(error instanceof ApiError && error.status === 401),
      },
    },
  }));
  useEffect(() => listenForLogout(client), [client]);
  return <QueryClientProvider client={client}>{children}</QueryClientProvider>;
}
