"use client";

import { useQuery } from "@tanstack/react-query";
import { useTranslations } from "next-intl";
import { api } from "./client";
import { ApiError, errorMessageKey } from "./errors";
import type { components } from "./schema";

type User = components["schemas"]["UserResponse"];

type ProfileQuery = {
  data?: User;
  errorMessage?: string;
  sessionExpired: boolean;
  isLoading: boolean;
  retry: () => void;
};

export function useMe(): ProfileQuery {
  const t = useTranslations("errors");
  const query = useQuery({
    queryKey: ["me"],
    queryFn: async () => {
      const { data, error, response } = await api.GET("/api/v1/me");
      if (!data) throw new ApiError(response.status, error?.errorCode);
      return data;
    },
  });
  const errorKey = query.error ? errorMessageKey(query.error) : undefined;
  return {
    data: query.data,
    retry: () => void query.refetch(),
    errorMessage: errorKey ? t(errorKey) : undefined,
    sessionExpired: errorKey === "sessionExpired",
    isLoading: query.isLoading,
  };
}
