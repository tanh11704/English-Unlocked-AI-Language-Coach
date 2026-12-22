import { Suspense } from "react";
import { LoginForm } from "@/components/auth/LoginForm";
import { pageMetadata } from "@/i18n/pageMetadata";

export const generateMetadata = () => pageMetadata("login", "title");

export default function LoginPage() {
  return (
    <main className="mx-auto flex min-h-dvh max-w-sm flex-col justify-center px-4 py-8">
      <Suspense>
        <LoginForm />
      </Suspense>
    </main>
  );
}
