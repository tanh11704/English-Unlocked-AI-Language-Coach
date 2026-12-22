import { AppNav } from "@/components/nav/AppNav";

export default function ShellLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <div className="min-h-dvh pb-20 md:pt-16 md:pb-0">
      <main className="mx-auto max-w-3xl px-4 py-6">{children}</main>
      <AppNav />
    </div>
  );
}
