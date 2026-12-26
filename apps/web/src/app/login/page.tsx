import { Suspense } from "react";
import { LoginForm } from "@/components/auth/LoginForm";
import { RestoreSession } from "@/components/auth/RestoreSession";
import { pageMetadata } from "@/i18n/pageMetadata";

export const generateMetadata = () => pageMetadata("login", "title");

type Props = { searchParams: Promise<Record<string, string | string[] | undefined>> };

export default async function LoginPage({ searchParams }: Props) {
  const { restore, next } = await searchParams;
  if (restore === "1" && typeof next === "string") return <RestoreSession target={next} />;

  return (
    <main className="mx-auto flex min-h-dvh max-w-sm flex-col justify-center px-4 py-8">
      <Suspense>
        <LoginForm />
      </Suspense>
    </main>
  );
}
