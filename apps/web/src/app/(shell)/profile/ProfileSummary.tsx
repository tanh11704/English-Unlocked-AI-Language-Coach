"use client";

import { Mic } from "lucide-react";
import Link from "next/link";
import { usePathname, useSearchParams } from "next/navigation";
import { useTranslations } from "next-intl";
import { useEffect, useRef } from "react";
import { useMe } from "@/api/useMe";
import { Button } from "@/components/ui/button";
import { InterestSettings } from "../Interests";
import { LearnerSettings } from "./LearnerSettings";

export function ProfileSummary({ editInterests }: { editInterests: boolean }) {
  const section = useRef<HTMLElement>(null);
  useEffect(() => {
    // Back có thể khôi phục DOM cũ mà không gửi request qua middleware.
    function hide(event: PageTransitionEvent) {
      if (event.persisted && section.current) section.current.hidden = true;
    }
    function restore(event: PageTransitionEvent) {
      if (event.persisted) window.location.reload();
    }
    window.addEventListener("pagehide", hide);
    window.addEventListener("pageshow", restore);
    return () => {
      window.removeEventListener("pagehide", hide);
      window.removeEventListener("pageshow", restore);
    };
  }, []);

  const nav = useTranslations("nav");
  const t = useTranslations("comingSoon");
  return (
    <section ref={section} className="flex flex-col gap-3 rounded-xl border border-border bg-surface p-6">
      <h1 className="text-xl font-bold">{nav("profile")}</h1>
      <ProfileName editInterests={editInterests} />
      <Button asChild variant="outline" className="self-start">
        <Link href="/mic-check">
          <Mic aria-hidden="true" />
          {t("micCheck")}
        </Link>
      </Button>
    </section>
  );
}

function ProfileName({ editInterests }: { editInterests: boolean }) {
  const t = useTranslations("profile");
  const { data, isLoading, errorMessage, sessionExpired, retry } = useMe();

  if (isLoading) return <p role="status">{t("loading")}</p>;
  if (errorMessage) {
    return (
      <div className="flex flex-col items-start gap-3">
        <p role="alert">{errorMessage}</p>
        {sessionExpired ? (
          <LoginAgain />
        ) : (
          <Button variant="outline" onClick={retry}>
            {t("retry")}
          </Button>
        )}
      </div>
    );
  }
  return (
    <>
      <p className="wrap-anywhere text-lg font-semibold">{data?.displayName}</p>
      {data && <LearnerSettings key={data.id} />}
      {data && <InterestSettings key={data.id} initiallyOpen={editInterests} />}
    </>
  );
}

function LoginAgain() {
  const t = useTranslations("profile");
  const pathname = usePathname();
  const query = useSearchParams().toString();
  const next = query ? `${pathname}?${query}` : pathname;
  return (
    <Button asChild>
      <Link replace href={{ pathname: "/login", query: { next } }}>
        {t("loginAgain")}
      </Link>
    </Button>
  );
}
