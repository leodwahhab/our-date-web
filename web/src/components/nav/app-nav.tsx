"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Suspense } from "react";
import { Logo } from "@/components/logo";
import { cn } from "@/lib/cn";
import { useChrome } from "./chrome";

type NavIcon = "map" | "dates" | "us" | "me";

export type NavItem = { href: string; label: string; icon: NavIcon; matches: (path: string) => boolean };

const under = (path: string, prefix: string) => path === prefix || path.startsWith(`${prefix}/`);

/** The four tabs (plan-ux section 4). */
export const NAV_ITEMS: NavItem[] = [
  { href: "/", label: "Map", icon: "map", matches: (p) => p === "/" },
  { href: "/dates", label: "Dates", icon: "dates", matches: (p) => under(p, "/dates") },
  { href: "/us", label: "Us", icon: "us", matches: (p) => under(p, "/us") || under(p, "/join") },
  { href: "/me", label: "Me", icon: "me", matches: (p) => under(p, "/me") },
];

const PATHS: Record<NavIcon, string> = {
  map: "M9 4L3 6.5v13.5l6-2.5 6 2.5 6-2.5V4l-6 2.5zM9 4v13.5M15 6.5V20",
  dates: "M5 6h14v13H5zM5 10h14M9 3.5v4M15 3.5v4M12 13.2c-.9-.9-2.4-.4-2.4.9 0 1.2 1.3 2.2 2.4 2.9 1.1-.7 2.4-1.7 2.4-2.9 0-1.3-1.5-1.8-2.4-.9z",
  us: "M8.5 18s-5-3.1-5-7.1A2.9 2.9 0 0 1 8.5 9a2.9 2.9 0 0 1 5 1.9c0 4-5 7.1-5 7.1zM14.3 6.6A2.9 2.9 0 0 1 20.5 8c0 3.1-3.3 5.6-4.6 6.5",
  me: "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4.5 20.5c.8-3.6 3.9-5.5 7.5-5.5s6.7 1.9 7.5 5.5",
};

function NavGlyph({ icon }: { icon: NavIcon }) {
  return (
    <svg viewBox="0 0 24 24" width={24} height={24} fill="none" stroke="currentColor" strokeWidth={2} strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d={PATHS[icon]} />
    </svg>
  );
}

/**
 * Main navigation. Phones: a bottom tab bar, hidden while a sheet is full. Desktop (≥1024px): a
 * slim left rail. The current tab is marked with `aria-current`, a filled pill and bold text, not
 * color alone.
 */
export function AppNav() {
  // The path is request data on dynamic routes (e.g. /join/[code]): until it streams in, the tabs
  // render without a current one.
  return (
    <Suspense fallback={<NavBar pathname={null} />}>
      <CurrentNavBar />
    </Suspense>
  );
}

function CurrentNavBar() {
  return <NavBar pathname={usePathname() ?? "/"} />;
}

function NavBar({ pathname }: { pathname: string | null }) {
  const { sheetFull } = useChrome();

  return (
    <nav
      aria-label="Main"
      data-sheet-full={sheetFull || undefined}
      className={cn(
        "z-30 shrink-0 bg-surface shadow-sheet",
        "pb-[env(safe-area-inset-bottom)] lg:w-20 lg:pb-0 lg:shadow-[8px_0_32px_rgb(0_0_0/0.35)]",
        sheetFull ? "hidden lg:flex lg:flex-col" : "flex flex-col",
      )}
    >
      <Link href="/" aria-label="OurDate, our map" className="mx-auto mt-5 mb-4 hidden rounded-full lg:block">
        <Logo variant="mark" height={40} alt="" />
      </Link>
      <ul className="flex lg:flex-col lg:gap-2">
        {NAV_ITEMS.map((item) => {
          const active = pathname !== null && item.matches(pathname);
          return (
            <li key={item.href} className="flex-1 lg:flex-none">
              <Link
                href={item.href}
                aria-current={active ? "page" : undefined}
                className={cn(
                  "group flex h-16 flex-col items-center justify-center gap-0.5 rounded-card text-xs transition-colors duration-150",
                  active ? "font-extrabold text-foreground" : "font-semibold text-muted hover:text-foreground",
                )}
              >
                <span
                  className={cn(
                    "flex h-8 w-14 items-center justify-center rounded-full transition-colors duration-150",
                    active ? "bg-raised text-brand" : "group-hover:bg-raised/60",
                  )}
                >
                  <NavGlyph icon={item.icon} />
                </span>
                {item.label}
              </Link>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
