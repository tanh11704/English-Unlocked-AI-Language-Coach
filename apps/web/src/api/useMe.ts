"use client";

import { useQuery } from "@tanstack/react-query";
import { useTranslations } from "next-intl";
import { api } from "./client";
import { ApiError, errorMessageKey } from "./errors";
import type { components } from "./schema";

type User = components["schemas"]["UserResponse"];

export function useMe(): { data?: User; errorMessage?: string; isLoading: boolean; retry: () => void } {
  const t = useTranslations("errors");
  const query = useQuery({
    queryKey: ["me"],
    queryFn: async () => {
      const { data, error, response } = await api.GET("/api/v1/me");
      if (!data) throw new ApiError(response.status, error?.errorCode);
      return data;
    },
  });
  return {
    data: query.data,
    retry: () => void query.refetch(),
    errorMessage: query.error ? t(errorMessageKey(query.error)) : undefined,
    isLoading: query.isLoading,
  };
}
