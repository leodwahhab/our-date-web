"use client";

import type { ReactNode } from "react";
import { AppNav } from "./app-nav";
import { ChromeProvider } from "./chrome";

/**
 * Signed-in layout: content plus the main navigation (bottom tab bar on phones, left rail on
 * desktop). The content area scrolls; the map home fills it.
 */
export function AppShell({ children }: { children: ReactNode }) {
  return (
    <ChromeProvider>
      <div className="flex h-dvh flex-col lg:flex-row">
        <a
          href="#content"
          className="sr-only z-50 rounded-full bg-highlight px-4 py-2 font-bold text-highlight-foreground focus:not-sr-only focus:fixed focus:top-3 focus:left-3"
        >
          Skip to content
        </a>
        <div id="content" tabIndex={-1} className="relative flex min-h-0 flex-1 flex-col overflow-y-auto outline-none lg:order-last">
          {children}
        </div>
        <AppNav />
      </div>
    </ChromeProvider>
  );
}
