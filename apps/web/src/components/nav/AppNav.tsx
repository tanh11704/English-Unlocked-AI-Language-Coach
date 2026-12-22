"use client";

import { BookOpen, ChartLine, House, type LucideIcon, MessagesSquare, User } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useTranslations } from "next-intl";
import { cn } from "@/lib/utils";

type Tab = { key: "home" | "learn" | "ai" | "progress" | "profile"; href: string; icon: LucideIcon };

const tabs: Tab[] = [
  { key: "home", href: "/", icon: House },
  { key: "learn", href: "/learn", icon: BookOpen },
  { key: "ai", href: "/ai", icon: MessagesSquare },
  { key: "progress", href: "/progress", icon: ChartLine },
  { key: "profile", href: "/profile", icon: User },
];

function isActive(pathname: string, href: string) {
  return href === "/" ? pathname === "/" : pathname === href || pathname.startsWith(`${href}/`);
}

export function AppNav() {
  const t = useTranslations("nav");
  const pathname = usePathname();

  return (
    <nav
      aria-label={t("label")}
      className="fixed inset-x-0 bottom-0 z-10 border-t border-border bg-surface md:top-0 md:bottom-auto md:border-t-0 md:border-b"
    >
      <ul className="mx-auto flex max-w-3xl">
        {tabs.map(({ key, href, icon: Icon }) => {
          const active = isActive(pathname, href);
          return (
            <li key={key} className="flex-1">
              <Link
                href={href}
                aria-current={active ? "page" : undefined}
                className={cn(
                  "flex min-h-14 flex-col items-center justify-center gap-1 px-1 py-2 text-xs text-muted-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-inset md:flex-row md:text-sm",
                  active && "font-bold text-primary",
                )}
              >
                <Icon aria-hidden="true" className="size-6 md:size-5" strokeWidth={active ? 2.5 : 2} />
                {t(key)}
              </Link>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
