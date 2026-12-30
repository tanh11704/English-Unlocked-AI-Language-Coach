"use client";

import { useTranslations } from "next-intl";
import { useGetMe } from "./generated/endpoints/me/me";
import type { UserResponse } from "./generated/model";
import { errorMessageKey } from "./errors";

type ProfileQuery = {
  data?: UserResponse;
  errorMessage?: string;
  sessionExpired: boolean;
  isLoading: boolean;
  retry: () => void;
};

export function useMe(): ProfileQuery {
  const t = useTranslations("errors");
  const query = useGetMe({ query: { queryKey: ["me"] } });
  const errorKey = query.error ? errorMessageKey(query.error) : undefined;
  return {
    data: query.data,
    retry: () => void query.refetch(),
    errorMessage: errorKey ? t(errorKey) : undefined,
    sessionExpired: errorKey === "sessionExpired",
    isLoading: query.isLoading,
  };
}
