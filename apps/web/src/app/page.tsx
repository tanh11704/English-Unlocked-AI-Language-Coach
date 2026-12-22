import { getTranslations } from "next-intl/server";

export default async function HomePage() {
  const t = await getTranslations("app");
  return (
    <main className="flex min-h-screen flex-col items-center justify-center p-8">
      <h1 className="text-2xl font-bold">{t("name")}</h1>
      <p className="mt-4 text-sm">{t("description")}</p>
    </main>
  );
}
